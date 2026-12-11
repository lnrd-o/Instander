import com.android.tools.smali.dexlib2.AccessFlags;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.Field;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.MethodImplementation;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.reference.FieldReference;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.Reference;
import com.android.tools.smali.dexlib2.iface.reference.TypeReference;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Verifies all app-space Type/Method/Field references in classes32.dex resolve cleanly across base.apk DEX files.
 */
public final class DexVerifier {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: DexVerifier <base.apk>");
            System.exit(1);
        }
        Map<String, ClassDef> allClasses = new HashMap<>();
        DexBackedDexFile modDex = null;
        try (ZipFile zf = new ZipFile(args[0])) {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry ze = en.nextElement();
                String name = ze.getName();
                if (name.endsWith(".dex") && !name.contains("/")) {
                    byte[] bytes = readAll(zf.getInputStream(ze));
                    DexBackedDexFile dex = DexBackedDexFile.fromInputStream(Opcodes.getDefault(), new ByteArrayInputStream(bytes));
                    for (ClassDef cd : dex.getClasses()) {
                        allClasses.put(cd.getType(), cd);
                    }
                    if ("classes32.dex".equals(name)) {
                        modDex = dex;
                    }
                }
            }
        }
        if (modDex == null) {
            throw new IllegalStateException("classes32.dex not found in " + args[0]);
        }

        int errors = 0;
        int checkedRefs = 0;
        for (ClassDef cd : modDex.getClasses()) {
            // Check superclass/interfaces
            if (cd.getSuperclass() != null && isAppType(cd.getSuperclass()) && !allClasses.containsKey(cd.getSuperclass())) {
                System.err.println("[ERR] Missing superclass " + cd.getSuperclass() + " for " + cd.getType());
                errors++;
            }
            for (String iface : cd.getInterfaces()) {
                if (isAppType(iface) && !allClasses.containsKey(iface)) {
                    System.err.println("[ERR] Missing interface " + iface + " for " + cd.getType());
                    errors++;
                }
            }
            for (Method m : cd.getMethods()) {
                MethodImplementation impl = m.getImplementation();
                if (impl == null) continue;
                for (Instruction ins : impl.getInstructions()) {
                    if (!(ins instanceof ReferenceInstruction)) continue;
                    Reference ref = ((ReferenceInstruction) ins).getReference();
                    if (ref instanceof TypeReference) {
                        String t = stripArray(((TypeReference) ref).getType());
                        if (isAppType(t) && !allClasses.containsKey(t)) {
                            System.err.println("[ERR] Unresolved type " + t + " in " + cd.getType() + "->" + m.getName());
                            errors++;
                        }
                        checkedRefs++;
                    } else if (ref instanceof FieldReference) {
                        FieldReference fr = (FieldReference) ref;
                        String owner = fr.getDefiningClass();
                        if (isAppType(owner) && !owner.startsWith("Lme/instander/")) {
                            checkedRefs++;
                            if (!resolveField(allClasses, owner, fr.getName(), fr.getType())) {
                                System.err.println("[ERR] Unresolved field " + fr + " in " + cd.getType() + "->" + m.getName());
                                errors++;
                            }
                        }
                    } else if (ref instanceof MethodReference) {
                        MethodReference mr = (MethodReference) ref;
                        String owner = stripArray(mr.getDefiningClass());
                        if (isAppType(owner) && !owner.startsWith("Lme/instander/")) {
                            checkedRefs++;
                            Method resolved = resolveMethodDef(allClasses, owner, mr.getName(), mr.getParameterTypes(), mr.getReturnType());
                            if (resolved == null) {
                                System.err.println("[ERR] Unresolved method " + mr + " in " + cd.getType() + "->" + m.getName());
                                errors++;
                            } else {
                                Opcode op = ins.getOpcode();
                                ClassDef ownerCd = allClasses.get(owner);
                                boolean ownerIsIface = ownerCd != null && AccessFlags.INTERFACE.isSet(ownerCd.getAccessFlags());
                                boolean isStaticCall = op == Opcode.INVOKE_STATIC || op == Opcode.INVOKE_STATIC_RANGE;
                                boolean isIfaceCall = op == Opcode.INVOKE_INTERFACE || op == Opcode.INVOKE_INTERFACE_RANGE;
                                boolean isVirtualCall = op == Opcode.INVOKE_VIRTUAL || op == Opcode.INVOKE_VIRTUAL_RANGE;
                                if (isStaticCall != AccessFlags.STATIC.isSet(resolved.getAccessFlags())) {
                                    System.err.println("[ERR] Static mismatch for " + mr + " in " + cd.getType() + "->" + m.getName());
                                    errors++;
                                }
                                if (ownerCd != null && isIfaceCall && !ownerIsIface) {
                                    System.err.println("[ERR] invoke-interface on class " + mr + " in " + cd.getType() + "->" + m.getName());
                                    errors++;
                                }
                                if (ownerCd != null && isVirtualCall && ownerIsIface) {
                                    System.err.println("[ERR] invoke-virtual on interface " + mr + " in " + cd.getType() + "->" + m.getName());
                                    errors++;
                                }
                            }
                        }
                    }
                }
            }
        }
        System.out.println("DexVerifier: loaded " + allClasses.size() + " classes, checked " + checkedRefs + " app references, errors=" + errors);
        if (errors > 0) {
            System.exit(2);
        }
    }

    private static boolean isAppType(String t) {
        return t.startsWith("LX/") || t.startsWith("Lcom/instagram/") || t.startsWith("Linstagram/") || t.startsWith("Lme/instander/");
    }

    private static String stripArray(String t) {
        int i = 0;
        while (i < t.length() && t.charAt(i) == '[') i++;
        return t.substring(i);
    }

    private static boolean resolveField(Map<String, ClassDef> classes, String startType, String name, String type) {
        Queue<String> q = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        q.add(startType);
        while (!q.isEmpty()) {
            String cur = q.poll();
            if (!seen.add(cur)) continue;
            ClassDef cd = classes.get(cur);
            if (cd == null) continue;
            for (Field f : cd.getFields()) {
                if (f.getName().equals(name) && f.getType().equals(type)) return true;
            }
            if (cd.getSuperclass() != null) q.add(cd.getSuperclass());
            q.addAll(cd.getInterfaces());
        }
        return false;
    }

    private static Method resolveMethodDef(
            Map<String, ClassDef> classes, String startType, String name, List<? extends CharSequence> params, String ret) {
        Queue<String> q = new ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        q.add(startType);
        while (!q.isEmpty()) {
            String cur = q.poll();
            if (!seen.add(cur)) continue;
            ClassDef cd = classes.get(cur);
            if (cd == null) continue;
            for (Method m : cd.getMethods()) {
                if (m.getName().equals(name) && m.getReturnType().equals(ret) && sameParams(m.getParameterTypes(), params)) {
                    return m;
                }
            }
            if (cd.getSuperclass() != null) q.add(cd.getSuperclass());
            q.addAll(cd.getInterfaces());
        }
        return null;
    }

    private static boolean sameParams(List<? extends CharSequence> a, List<? extends CharSequence> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).toString().equals(b.get(i).toString())) return false;
        }
        return true;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return out.toByteArray();
    }
}
