import com.android.tools.smali.baksmali.Adaptors.ClassDefinition;
import com.android.tools.smali.baksmali.BaksmaliOptions;
import com.android.tools.smali.baksmali.formatter.BaksmaliWriter;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.MethodImplementation;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.Reference;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;
import com.android.tools.smali.dexlib2.iface.reference.TypeReference;

import java.io.*;
import java.util.*;
import java.util.zip.*;

public class DexInspector {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: DexInspector <apk> <cmd> [arg...]");
            System.err.println("Commands: findstr <str> | findref <substr> | dumpclass <dex> <classDesc>");
            System.exit(1);
        }
        String apkPath = args[0];
        String cmd = args[1];

        if ("findclass".equals(cmd)) {
            List<String> targets = Arrays.asList(Arrays.copyOfRange(args, 2, args.length));
            try (ZipFile zf = new ZipFile(apkPath)) {
                Enumeration<? extends ZipEntry> en = zf.entries();
                List<String> dexNames = new ArrayList<>();
                while (en.hasMoreElements()) {
                    String n = en.nextElement().getName();
                    if (n.endsWith(".dex") && !n.contains("/")) dexNames.add(n);
                }
                Collections.sort(dexNames);
                for (String dn : dexNames) {
                    byte[] bytes = readAll(zf.getInputStream(zf.getEntry(dn)));
                    DexBackedDexFile dex = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), new ByteArrayInputStream(bytes));
                    for (ClassDef cd : dex.getClasses()) {
                        for (String t : targets) {
                            if (cd.getType().contains(t)) {
                                System.out.println(dn + " :: " + cd.getType());
                                break;
                            }
                        }
                    }
                }
            }
            return;
        }

        if ("dumpmany".equals(cmd)) {
            File outDir = new File(args[2]);
            outDir.mkdirs();
            Map<String, List<String>> byDex = new LinkedHashMap<>();
            for (int i = 3; i < args.length; i++) {
                String[] parts = args[i].split(":", 2);
                byDex.computeIfAbsent(parts[0], k -> new ArrayList<>()).add(parts[1]);
            }
            try (ZipFile zf = new ZipFile(apkPath)) {
                BaksmaliOptions opts = new BaksmaliOptions();
                for (Map.Entry<String, List<String>> e : byDex.entrySet()) {
                    String dexName = e.getKey();
                    ZipEntry ze = zf.getEntry(dexName);
                    if (ze == null) continue;
                    byte[] bytes = readAll(zf.getInputStream(ze));
                    DexBackedDexFile dex = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), new ByteArrayInputStream(bytes));
                    for (ClassDef cd : dex.getClasses()) {
                        for (String q : e.getValue()) {
                            if (cd.getType().equals(q) || cd.getType().contains(q)) {
                                String safe = cd.getType().replaceAll("[^a-zA-Z0-9._-]", "_");
                                if (safe.length() > 80) safe = safe.substring(0, 80);
                                File outFile = new File(outDir, dexName + "__" + safe + ".smali");
                                try (Writer fw = new OutputStreamWriter(new FileOutputStream(outFile), "UTF-8");
                                     BaksmaliWriter bw = new BaksmaliWriter(fw)) {
                                    new ClassDefinition(opts, cd).writeTo(bw);
                                }
                                System.out.println("Wrote " + outFile.getName() + " (" + cd.getType() + ")");
                                break;
                            }
                        }
                    }
                }
            }
            return;
        }

        if ("dumpclass".equals(cmd)) {
            String dexName = args[2];
            String targetDesc = args[3];
            try (ZipFile zf = new ZipFile(apkPath)) {
                ZipEntry ze = zf.getEntry(dexName);
                byte[] bytes = readAll(zf.getInputStream(ze));
                DexBackedDexFile dex = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), new ByteArrayInputStream(bytes));
                BaksmaliOptions opts = new BaksmaliOptions();
                for (ClassDef cd : dex.getClasses()) {
                    if (cd.getType().equals(targetDesc) || cd.getType().contains(targetDesc)) {
                        StringWriter sw = new StringWriter();
                        BaksmaliWriter bw = new BaksmaliWriter(sw);
                        new ClassDefinition(opts, cd).writeTo(bw);
                        bw.flush();
                        System.out.println("=== " + dexName + " :: " + cd.getType() + " ===");
                        System.out.println(sw.toString());
                    }
                }
            }
            return;
        }

        List<String> targets = Arrays.asList(Arrays.copyOfRange(args, 2, args.length));
        try (ZipFile zf = new ZipFile(apkPath)) {
            List<String> dexNames = new ArrayList<>();
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (n.endsWith(".dex") && !n.contains("/")) dexNames.add(n);
            }
            Collections.sort(dexNames);
            for (String dn : dexNames) {
                byte[] bytes = readAll(zf.getInputStream(zf.getEntry(dn)));
                DexBackedDexFile dex = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), new ByteArrayInputStream(bytes));
                for (ClassDef cd : dex.getClasses()) {
                    for (Method m : cd.getMethods()) {
                        MethodImplementation impl = m.getImplementation();
                        if (impl == null) continue;
                        for (Instruction ins : impl.getInstructions()) {
                            if (ins instanceof ReferenceInstruction) {
                                Reference ref = ((ReferenceInstruction) ins).getReference();
                                String val = ref.toString();
                                if ("findstr".equals(cmd) && ref instanceof StringReference) {
                                    String s = ((StringReference) ref).getString();
                                    for (String t : targets) {
                                        if (s.contains(t)) {
                                            System.out.printf("[%s] %s->%s%s  :: STR \"%s\"%n", dn, cd.getType(), m.getName(), sig(m), trunc(s));
                                            break;
                                        }
                                    }
                                } else if ("findref".equals(cmd)) {
                                    for (String t : targets) {
                                        if (val.contains(t)) {
                                            System.out.printf("[%s] %s->%s%s  :: REF %s%n", dn, cd.getType(), m.getName(), sig(m), val);
                                            break;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    static String sig(Method m) {
        StringBuilder sb = new StringBuilder("(");
        for (CharSequence p : m.getParameterTypes()) sb.append(p);
        sb.append(")").append(m.getReturnType());
        return sb.toString();
    }

    static String trunc(String s) {
        s = s.replace("\n", "\\n").replace("\r", "\\r");
        return s.length() > 100 ? s.substring(0, 100) + "..." : s;
    }

    static byte[] readAll(InputStream is) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int r;
        while ((r = is.read(buf)) != -1) bos.write(buf, 0, r);
        return bos.toByteArray();
    }
}
