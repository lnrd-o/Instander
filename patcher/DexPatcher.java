import com.android.tools.smali.dexlib2.AccessFlags;
import com.android.tools.smali.dexlib2.DexFileFactory;
import com.android.tools.smali.dexlib2.Format;
import com.android.tools.smali.dexlib2.Opcode;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.builder.BuilderInstruction;
import com.android.tools.smali.dexlib2.builder.BuilderOffsetInstruction;
import com.android.tools.smali.dexlib2.builder.Label;
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10t;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction12x;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction20bc;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction20t;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21ih;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21lh;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21s;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22b;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22cs;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22s;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22t;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22x;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction30t;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31c;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31i;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction31t;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction32x;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction45cc;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction4rcc;
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction51l;
import com.android.tools.smali.dexlib2.builder.BuilderSwitchPayload;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.ClassDef;
import com.android.tools.smali.dexlib2.iface.DexFile;
import com.android.tools.smali.dexlib2.iface.Method;
import com.android.tools.smali.dexlib2.iface.MethodImplementation;
import com.android.tools.smali.dexlib2.iface.MethodParameter;
import com.android.tools.smali.dexlib2.iface.TryBlock;
import com.android.tools.smali.dexlib2.iface.ExceptionHandler;
import com.android.tools.smali.dexlib2.iface.debug.DebugItem;
import com.android.tools.smali.dexlib2.iface.debug.EndLocal;
import com.android.tools.smali.dexlib2.iface.debug.RestartLocal;
import com.android.tools.smali.dexlib2.iface.debug.StartLocal;
import com.android.tools.smali.dexlib2.iface.instruction.FieldOffsetInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.Instruction;
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.ThreeRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.VerificationErrorInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.DualReferenceInstruction;
import com.android.tools.smali.dexlib2.iface.instruction.formats.ArrayPayload;
import com.android.tools.smali.dexlib2.iface.reference.FieldReference;
import com.android.tools.smali.dexlib2.iface.reference.MethodReference;
import com.android.tools.smali.dexlib2.iface.reference.Reference;
import com.android.tools.smali.dexlib2.iface.reference.StringReference;
import com.android.tools.smali.dexlib2.iface.reference.TypeReference;
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef;
import com.android.tools.smali.dexlib2.immutable.ImmutableDexFile;
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod;
import com.android.tools.smali.dexlib2.immutable.debug.ImmutableEndLocal;
import com.android.tools.smali.dexlib2.immutable.debug.ImmutableRestartLocal;
import com.android.tools.smali.dexlib2.immutable.debug.ImmutableStartLocal;
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference;
import com.android.tools.smali.dexlib2.rewriter.DexRewriter;
import com.android.tools.smali.dexlib2.rewriter.Rewriter;
import com.android.tools.smali.dexlib2.rewriter.RewriterModule;
import com.android.tools.smali.dexlib2.rewriter.Rewriters;
import com.android.tools.smali.dexlib2.rewriter.TypeRewriter;
import com.android.tools.smali.dexlib2.writer.io.FileDataStore;
import com.android.tools.smali.dexlib2.writer.pool.DexPool;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Patches stock Instagram v458 DEX files and emits rewritten mod classes32.dex.
 */
public final class DexPatcher {
    private static final String MOD_APP = "Lme/instander/mod/ModApp;";
    private static final String MOD_CONFIG = "Lme/instander/mod/ModConfig;";
    private static final String SETTINGS_UI = "Lme/instander/mod/SettingsUI;";
    private static final String AD_BLOCKER = "Lme/instander/mod/AdBlocker;";
    private static final String GHOST_MODE = "Lme/instander/mod/GhostMode;";
    private static final String QUALITY_TWEAKS = "Lme/instander/mod/QualityTweaks;";
    private static final String NOTIFICATION_GUARD = "Lme/instander/mod/NotificationGuard;";
    private static final String MEDIA_DOWNLOADER = "Lme/instander/mod/MediaDownloader;";
    private static final String COMMENT_TOOLS = "Lme/instander/mod/CommentTools;";
    private static final String FOLLOW_BADGE = "Lme/instander/mod/ProfileFollowBadge;";
    private static final String UNFOLLOWER_TRACKER = "Lme/instander/mod/UnfollowerTracker;";

    @FunctionalInterface
    private interface MethodPatch {
        void patch(Method method, MutableMethodImplementation impl, int origLocals);
    }

    private static final class HookSpec {
        final String classType;
        final String methodName;
        final List<String> paramTypes; // null = match any params
        final String returnType;       // null = match any return type
        final int extraLocals;
        final MethodPatch patcher;
        boolean matched;

        HookSpec(String classType, String methodName, List<String> paramTypes, String returnType,
                 int extraLocals, MethodPatch patcher) {
            this.classType = classType;
            this.methodName = methodName;
            this.paramTypes = paramTypes;
            this.returnType = returnType;
            this.extraLocals = extraLocals;
            this.patcher = patcher;
        }

        boolean matches(Method m) {
            if (!m.getName().equals(methodName)) return false;
            if (returnType != null && !m.getReturnType().equals(returnType)) return false;
            if (paramTypes != null) {
                List<? extends CharSequence> actual = m.getParameterTypes();
                if (actual.size() != paramTypes.size()) return false;
                for (int i = 0; i < paramTypes.size(); i++) {
                    if (!actual.get(i).toString().equals(paramTypes.get(i))) return false;
                }
            }
            return true;
        }

        String id() {
            return classType + "->" + methodName + (paramTypes != null ? paramTypes : "(any)");
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            System.err.println("Usage: DexPatcher <modDexFile> <stockDexDir> <outDexDir>");
            System.exit(1);
        }
        File modDexIn = new File(args[0]);
        File stockDir = new File(args[1]);
        File outDir = new File(args[2]);
        if (!outDir.exists() && !outDir.mkdirs()) {
            throw new IOException("Cannot create output dir: " + outDir);
        }

        rewriteModDex(modDexIn, new File(outDir, "classes32.dex"));

        Map<String, List<HookSpec>> plan = buildPatchPlan();
        for (Map.Entry<String, List<HookSpec>> entry : plan.entrySet()) {
            String dexName = entry.getKey();
            File inDex = new File(stockDir, dexName);
            File outDex = new File(outDir, dexName);
            patchDexFile(dexName, inDex, outDex, entry.getValue());
        }
        System.out.println("All DEX files patched successfully.");
    }

    private static void rewriteModDex(File modDexIn, File modDexOut) throws IOException {
        DexBackedDexFile rawMod = DexFileFactory.loadDexFile(modDexIn, Opcodes.forApi(28));
        DexRewriter rewriter = new DexRewriter(new RewriterModule() {
            @Override
            public Rewriter<String> getTypeRewriter(Rewriters rewriters) {
                return new TypeRewriter() {
                    @Override
                    protected String rewriteUnwrappedType(String type) {
                        if (type.startsWith("Llxshim/_")) {
                            return "LX/" + type.substring("Llxshim/_".length());
                        }
                        if (type.startsWith("Llxshim/")) {
                            throw new IllegalStateException("Unexpected lxshim class without underscore prefix: " + type);
                        }
                        return type;
                    }
                };
            }

            @Override
            public Rewriter<MethodReference> getMethodReferenceRewriter(Rewriters rewriters) {
                final Rewriter<MethodReference> base = super.getMethodReferenceRewriter(rewriters);
                return value -> {
                    if ("Llxshim/_0osi;".equals(value.getDefiningClass()) && "<init>".equals(value.getName())) {
                        return new ImmutableMethodReference("Ljava/lang/Object;", "<init>", Collections.emptyList(), "V");
                    }
                    return base.rewrite(value);
                };
            }
        });
        DexFile rewritten = rewriter.getDexFileRewriter().rewrite(rawMod);
        writeDex(modDexOut, rewritten);

        DexBackedDexFile check = DexFileFactory.loadDexFile(modDexOut, Opcodes.forApi(28));
        for (TypeReference tr : check.getTypeReferences()) {
            String s = tr.getType();
            if (s.contains("lxshim")) {
                throw new IllegalStateException("Residual lxshim type found in classes32.dex: " + s);
            }
        }
        System.out.println("[OK] classes32.dex rewritten (" + check.getClasses().size() + " classes, 0 lxshim residuals)");
    }

    private static void patchDexFile(String dexName, File inDex, File outDex, List<HookSpec> specs) throws IOException {
        if (!inDex.isFile()) {
            throw new IOException("Missing input dex: " + inDex);
        }
        DexBackedDexFile dex = DexFileFactory.loadDexFile(inDex, Opcodes.getDefault());
        Map<String, List<HookSpec>> byClass = new HashMap<>();
        for (HookSpec hs : specs) {
            byClass.computeIfAbsent(hs.classType, k -> new ArrayList<>()).add(hs);
        }

        List<ClassDef> newClasses = new ArrayList<>(dex.getClasses().size());
        for (ClassDef cd : dex.getClasses()) {
            List<HookSpec> clsHooks = byClass.get(cd.getType());
            if (clsHooks == null) {
                newClasses.add(cd);
                continue;
            }
            newClasses.add(patchClass(cd, clsHooks));
        }

        for (HookSpec hs : specs) {
            if (!hs.matched) {
                throw new IllegalStateException("Unmatched hook in " + dexName + ": " + hs.id());
            }
        }

        ImmutableDexFile patchedDex = new ImmutableDexFile(dex.getOpcodes(), newClasses);
        writeDex(outDex, patchedDex);
        System.out.println("[OK] " + dexName + " patched (" + specs.size() + " hooks)");
    }

    private static void writeDex(File outFile, DexFile dexFile) throws IOException {
        if (outFile.exists() && !outFile.delete()) {
            throw new IOException("Could not delete existing file: " + outFile);
        }
        FileDataStore store = new FileDataStore(outFile);
        try {
            DexPool.writeTo(store, dexFile);
        } finally {
            store.close();
        }
    }

    private static ClassDef patchClass(ClassDef cd, List<HookSpec> clsHooks) {
        List<Method> newMethods = new ArrayList<>();
        for (Method m : cd.getMethods()) {
            Method patched = m;
            for (HookSpec hs : clsHooks) {
                if (hs.matches(patched)) {
                    if (hs.matched) {
                        throw new IllegalStateException("Duplicate method match for " + hs.id());
                    }
                    hs.matched = true;
                    MethodImplementation origImpl = patched.getImplementation();
                    if (origImpl == null) {
                        throw new IllegalStateException("Abstract/native method matched: " + hs.id());
                    }
                    int paramRegs = countParamRegisters(patched);
                    int origLocals = origImpl.getRegisterCount() - paramRegs;
                    MutableMethodImplementation mutImpl = prepareImplementation(patched, origImpl, origLocals, hs.extraLocals);
                    hs.patcher.patch(patched, mutImpl, origLocals);
                    patched = new ImmutableMethod(
                            patched.getDefiningClass(),
                            patched.getName(),
                            patched.getParameters(),
                            patched.getReturnType(),
                            patched.getAccessFlags(),
                            patched.getAnnotations(),
                            patched.getHiddenApiRestrictions(),
                            mutImpl);
                }
            }
            newMethods.add(patched);
        }
        return new ImmutableClassDef(
                cd.getType(),
                cd.getAccessFlags(),
                cd.getSuperclass(),
                cd.getInterfaces(),
                cd.getSourceFile(),
                cd.getAnnotations(),
                cd.getFields(),
                newMethods);
    }

    private static Map<String, List<HookSpec>> buildPatchPlan() {
        Map<String, List<HookSpec>> map = new HashMap<>();

        // 1 & 14: classes3.dex
        addHook(map, "classes3.dex", new HookSpec(
                "Lcom/instagram/app/InstagramAppShell;", "onCreate",
                Collections.emptyList(), "V", 0,
                DexPatcher::patchAppShellOnCreate));
        addHook(map, "classes3.dex", new HookSpec(
                "LX/03z9;", "A07",
                Arrays.asList("LX/05uN;", "LX/0Opb;", "LX/01u1;", "LX/0gIt;", "LX/0ogt;", "Ljava/lang/String;", "Z"), "V",
                0, DexPatcher::patchFeedMenuBuilder));

        // 2: classes2.dex
        addHook(map, "classes2.dex", new HookSpec(
                "Lcom/instagram/mainactivity/InstagramMainActivity;", "A06",
                Arrays.asList("Landroid/view/ViewGroup;", "Lcom/instagram/mainactivity/InstagramMainActivity;",
                        "LX/05pY;", "LX/0TXX;", "Lkotlin/jvm/functions/Function1;", "I", "Z", "Z"),
                "Landroid/view/View;", 0, DexPatcher::patchMainActivityFeedTab));
        addHook(map, "classes2.dex", new HookSpec(
                "LX/06uV;", "A00",
                Arrays.asList("LX/06AA;", "LX/06uU;"),
                "V", 0, DexPatcher::patchTigonResponseStarted));
        addHook(map, "classes2.dex", new HookSpec(
                "LX/06uV;", "A06",
                Arrays.asList("LX/06uU;", "Ljava/nio/ByteBuffer;"),
                "V", 0, DexPatcher::patchTigonResponseBody));
        addHook(map, "classes2.dex", new HookSpec(
                "LX/06uV;", "A03",
                Collections.singletonList("LX/06uU;"),
                "V", 0, DexPatcher::patchTigonResponseComplete));
        addHook(map, "classes2.dex", new HookSpec(
                "LX/06uV;", "A05",
                Arrays.asList("LX/06uU;", "Ljava/io/IOException;"),
                "V", 0, DexPatcher::patchTigonResponseError));

        // 3, 4, 5, 6, 21, 22: classes.dex
        addHook(map, "classes.dex", new HookSpec(
                "Lcom/instagram/api/tigon/TigonServiceLayer;", "startRequestInternal",
                Arrays.asList("LX/06uU;", "LX/03no;", "LX/06uV;"), "LX/0DaZ;", 0,
                DexPatcher::patchTigonStartRequest));
        addHook(map, "classes.dex", new HookSpec(
                "Lcom/instagram/api/tigon/TigonServiceLayer;", "setupHeaders",
                Collections.singletonList("LX/06uU;"), "V", 0,
                DexPatcher::patchTigonSetupHeaders));
        addHook(map, "classes.dex", new HookSpec(
                "Lcom/instagram/service/tigon/IGTigonAuthHandler;", "getAllHeaders",
                Collections.singletonList("Ljava/lang/String;"), "Ljava/util/Map;", 0,
                DexPatcher::patchTigonAuthHandler));
        addHook(map, "classes.dex", new HookSpec(
                "LX/06mo;", "A03",
                Arrays.asList("Lcom/instagram/model/mediasize/ImageInfo;", "Ljava/lang/Integer;", "I"),
                "Lcom/instagram/model/mediasize/ExtendedImageUrl;", 0,
                DexPatcher::patchImageMaxWidth));
        addHook(map, "classes.dex", new HookSpec(
                "LX/06hu;", "A00",
                Collections.singletonList("Lcom/instagram/common/session/UserSession;"), "Z", 0,
                DexPatcher::patchVideoAutoplay));
        addHook(map, "classes.dex", new HookSpec(
                "LX/04wk;", "AOK",
                Arrays.asList("LX/05jX;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/util/List;", "Z"),
                "LX/0IwD;", 4, DexPatcher::patchDirectNotifBuilder));

        // 7: classes12.dex
        addHook(map, "classes12.dex", new HookSpec(
                "Linstagram/features/direct/notifications/impl/internal/DirectNotificationActionService;", "onHandleIntent",
                Collections.singletonList("Landroid/content/Intent;"), "V", 4,
                DexPatcher::patchNotifActionService));

        // 8: classes11.dex
        addHook(map, "classes11.dex", new HookSpec(
                "LX/0869;", "A0A",
                Arrays.asList("Lcom/instagram/common/session/UserSession;", "LX/01nJ;",
                        "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;"),
                "V", 0, DexPatcher::patchDmSeen));

        // 9, 10, 17, 19: classes7.dex
        addHook(map, "classes7.dex", new HookSpec(
                "LX/0Fox;", "A00",
                Arrays.asList("LX/0Fox;", "Ljava/lang/String;"), "V", 0,
                DexPatcher::patchTypingIndicator));
        addHook(map, "classes7.dex", new HookSpec(
                "LX/0Apy;", "A0L",
                Arrays.asList("Landroid/view/View;", "LX/0Be8;", "LX/0PDm;", "LX/0Apy;", "LX/0VOs;", "Z"),
                "V", 3, DexPatcher::patchProfileAvatar));
        addHook(map, "classes7.dex", new HookSpec(
                "LX/0Apy;", "A0E",
                Arrays.asList("Landroid/app/Activity;", "LX/05lR;", "LX/03E8;", "Lcom/instagram/common/session/UserSession;",
                        "LX/0Nxw;", "LX/0PDm;", "LX/0Pc6;", "LX/0Apy;", "LX/0VOs;", "LX/0nif;", "LX/02df;",
                        "LX/05lX;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;",
                        "Lkotlin/jvm/functions/Function0;", "Lkotlin/jvm/functions/Function0;"),
                "V", 0, DexPatcher::patchProfileFollowBadge));
        addHook(map, "classes7.dex", new HookSpec(
                "LX/0Bl5;", "bindView",
                Arrays.asList("I", "Landroid/view/View;", "Ljava/lang/Object;", "Ljava/lang/Object;"),
                "V", 0, DexPatcher::patchProfileHeaderBinder));
        addHook(map, "classes7.dex", new HookSpec(
                "LX/050Q;", "A01",
                Arrays.asList("Lcom/instagram/model/reels/ReelItem;", "LX/06hU;"),
                "LX/0jpJ;", 0, DexPatcher::patchStoryHelperCreation));

        // 11: classes6.dex
        addHook(map, "classes6.dex", new HookSpec(
                "LX/0JXN;", "A0F",
                Arrays.asList("Lcom/instagram/common/session/UserSession;", "Lcom/instagram/model/reels/ReelItem;"),
                "Z", 0, DexPatcher::patchStoryAutoplay));

        // 12: classes9.dex
        addHook(map, "classes9.dex", new HookSpec(
                "LX/0604;", "A07",
                Arrays.asList("LX/0gUj;", "Lcom/instagram/common/session/UserSession;"), "Z", 0,
                DexPatcher::patchReelDownloadOptionGate));

        // 13: classes5.dex
        addHook(map, "classes5.dex", new HookSpec(
                "LX/0AF9;", "A0B",
                Arrays.asList("LX/0Tad;", "LX/0AF9;", "Ljava/util/List;", "I"), "V", 0,
                DexPatcher::patchReelDownloadClick));

        // 15a & 15b: classes16.dex
        addHook(map, "classes16.dex", new HookSpec(
                "LX/0S6Y;", "onLongPress",
                Collections.singletonList("Landroid/view/MotionEvent;"), "V", 0,
                DexPatcher::patchCommentLongPress));
        addHook(map, "classes16.dex", new HookSpec(
                "LX/0S6b;", "onLongPress",
                Collections.singletonList("Landroid/view/MotionEvent;"), "V", 0,
                DexPatcher::patchCommentLongPress));

        // 16a, 16b, 16c, 16d: classes21.dex
        addHook(map, "classes21.dex", new HookSpec(
                "LX/0jpJ;", "A01",
                Arrays.asList("Landroid/content/DialogInterface$OnClickListener;",
                        "Landroid/content/DialogInterface$OnDismissListener;", "LX/0jpJ;", "[Ljava/lang/CharSequence;"),
                null, 0, DexPatcher::patchStoryDialogArray));
        addHook(map, "classes21.dex", new HookSpec(
                "LX/0jpJ;", "A0u",
                null, "V", 2, DexPatcher::patchStorySheetOption));
        addHook(map, "classes21.dex", new HookSpec(
                "LX/0jpJ;", "A0F",
                Arrays.asList("Landroid/content/Context;", "LX/0gIt;", "Lcom/instagram/model/reels/ReelItem;",
                        "LX/0jpJ;", "LX/050p;"),
                "V", 0, DexPatcher::patchStoryGItSheet));
        addHook(map, "classes21.dex", new HookSpec(
                "LX/0jpJ;", "A0y",
                Collections.singletonList("Z"), "V", 0,
                DexPatcher::patchStoryRecordHelper));

        // 18: classes20.dex
        addHook(map, "classes20.dex", new HookSpec(
                "LX/0hMA;", "<init>",
                Collections.singletonList("LX/0U9b;"), "V", 0,
                DexPatcher::patchStoryU9bDialogInit));

        return map;
    }

    private static void addHook(Map<String, List<HookSpec>> map, String dex, HookSpec spec) {
        map.computeIfAbsent(dex, k -> new ArrayList<>()).add(spec);
    }

    // ==================== Individual Hook Patchers ====================

    private static void patchAppShellOnCreate(Method m, MutableMethodImplementation impl, int origLocals) {
        List<BuilderInstruction> insns = impl.getInstructions();
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_SUPER && ins instanceof ReferenceInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("Landroid/app/Application;") && mr.getName().equals("onCreate")) {
                    int appReg = ((FiveRegisterInstruction) ins).getRegisterC();
                    List<BuilderInstruction> hook = Collections.singletonList(
                            invokeStatic1(appReg, methodRef(MOD_APP, "init", Collections.singletonList("Landroid/app/Application;"), "V"))
                    );
                    insertBeforePreservingLabels(impl, i + 1, hook);
                    System.out.println("  -> Hook 1 (InstagramAppShell.onCreate): v" + appReg);
                    return;
                }
            }
        }
        throw new IllegalStateException("Application.onCreate invoke-super not found in InstagramAppShell.onCreate");
    }

    private static void patchMainActivityFeedTab(Method m, MutableMethodImplementation impl, int origLocals) {
        List<BuilderInstruction> insns = impl.getInstructions();
        int actReg = -1;
        boolean sawFeedEnum = false;
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (actReg == -1 && ins.getOpcode() == Opcode.IGET_OBJECT && ins instanceof TwoRegisterInstruction) {
                FieldReference fr = (FieldReference) ((ReferenceInstruction) ins).getReference();
                if (fr.getDefiningClass().equals("Lcom/instagram/mainactivity/InstagramMainActivity;")
                        && fr.getName().equals("A08")) {
                    actReg = ((TwoRegisterInstruction) ins).getRegisterB();
                }
            }
            if (ins.getOpcode() == Opcode.SGET_OBJECT && ins instanceof ReferenceInstruction) {
                FieldReference fr = (FieldReference) ((ReferenceInstruction) ins).getReference();
                if (fr.getDefiningClass().equals("LX/05pY;") && fr.getName().equals("A0C")) {
                    sawFeedEnum = true;
                }
            }
            if (sawFeedEnum && ins.getOpcode() == Opcode.INVOKE_VIRTUAL && ins instanceof FiveRegisterInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("LX/01mI;") && mr.getName().equals("A0O")) {
                    if (actReg == -1 || actReg > 15) {
                        throw new IllegalStateException("Expected valid actReg <= 15 (v10), got v" + actReg);
                    }
                    int listenerReg = ((FiveRegisterInstruction) ins).getRegisterD();
                    if (listenerReg > 15) {
                        throw new IllegalStateException("Expected listenerReg <= 15 in A0O, got v" + listenerReg);
                    }
                    List<BuilderInstruction> hook = Arrays.asList(
                            new BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, actReg, 0, 0, 0, 0,
                                    methodRef(SETTINGS_UI, "createFeedTabLongClickListener",
                                            Collections.singletonList("Landroid/app/Activity;"),
                                            "Landroid/view/View$OnLongClickListener;")),
                            new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, listenerReg)
                    );
                    insertBeforePreservingLabels(impl, i, hook);
                    System.out.println("  -> Hook 2 (InstagramMainActivity.A06): activity=v" + actReg + ", listener=v" + listenerReg);
                    return;
                }
            }
        }
        throw new IllegalStateException("FEED tab LX/01mI.A0O call not found in InstagramMainActivity.A06");
    }

    private static void patchTigonStartRequest(Method m, MutableMethodImplementation impl, int origLocals) {
        int p1 = origLocals + 1;
        int p3 = origLocals + 3;
        if (origLocals < 2) throw new IllegalStateException("Need >=2 locals in TigonServiceLayer.startRequestInternal");
        Label allowLabel = impl.newLabelForIndex(0);
        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 0, p1),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 1, p3),
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, 0, 1, 0, 0, 0,
                        methodRef(AD_BLOCKER, "maybeInterceptRequest", Arrays.asList("LX/06uU;", "LX/06uV;"), "LX/0DaZ;")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 0),
                new BuilderInstruction21t(Opcode.IF_EQZ, 0, allowLabel),
                new BuilderInstruction11x(Opcode.RETURN_OBJECT, 0)
        );
        prependAtZero(impl, hook);
        System.out.println("  -> Hook 3 (TigonServiceLayer.startRequestInternal): p1=v" + p1 + ", p3=v" + p3);
    }

    private static void patchImageMaxWidth(Method m, MutableMethodImplementation impl, int origLocals) {
        List<BuilderInstruction> insns = impl.getInstructions();
        int matchIdx = -1;
        int matchReg = -1;
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins instanceof WideLiteralInstruction && ((WideLiteralInstruction) ins).getWideLiteral() == 1080L) {
                if (matchIdx != -1) throw new IllegalStateException("Multiple 1080 constants in LX/06mo.A03");
                matchIdx = i;
                matchReg = ((OneRegisterInstruction) ins).getRegisterA();
            }
        }
        if (matchIdx == -1) throw new IllegalStateException("1080 constant not found in LX/06mo.A03");
        List<BuilderInstruction> hook = Arrays.asList(
                invokeStatic1(matchReg, methodRef(QUALITY_TWEAKS, "adjustMaxImageWidth", Collections.singletonList("I"), "I")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT, matchReg)
        );
        insertBeforePreservingLabels(impl, matchIdx + 1, hook);
        System.out.println("  -> Hook 4 (LX/06mo.A03): reg=v" + matchReg + " @ idx " + matchIdx);
    }

    private static void patchVideoAutoplay(Method m, MutableMethodImplementation impl, int origLocals) {
        injectBoolOverrideAtEntry(impl, origLocals, QUALITY_TWEAKS, "shouldDisableVideoAutoplay", true, true);
        System.out.println("  -> Hook 5 (LX/06hu.A00)");
    }

    private static void patchDirectNotifBuilder(Method m, MutableMethodImplementation impl, int origLocals) {
        int s0 = origLocals;
        List<BuilderInstruction> insns = impl.getInstructions();
        int a05MoveIdx = -1;
        int builderReg = -1;
        int recordReg = -1;
        int recipientReg = -1;
        int threadIdReg = -1;

        for (int i = 0; i < insns.size() - 1; i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_STATIC_RANGE && ins instanceof ReferenceInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("LX/0HgH;") && mr.getName().equals("A05")
                        && mr.getReturnType().equals("LX/00Hv;")) {
                    RegisterRangeInstruction rr = (RegisterRangeInstruction) ins;
                    if (rr.getRegisterCount() < 6) {
                        throw new IllegalStateException("Unexpected LX/0HgH.A05 regCount: " + rr.getRegisterCount());
                    }
                    int start = rr.getStartRegister();
                    recordReg = start + 2;
                    recipientReg = start + 4;
                    threadIdReg = start + 5;
                    BuilderInstruction next = insns.get(i + 1);
                    if (next.getOpcode() != Opcode.MOVE_RESULT_OBJECT) {
                        throw new IllegalStateException("Expected move-result-object after LX/0HgH.A05");
                    }
                    builderReg = ((OneRegisterInstruction) next).getRegisterA();
                    a05MoveIdx = i + 1;
                    break;
                }
            }
        }
        if (a05MoveIdx == -1) throw new IllegalStateException("LX/0HgH.A05 not found in LX/04wk.AOK");

        // Find all LX/00Hv;->A04()Landroid/app/Notification; call sites BEFORE mutating
        List<Integer> a04Indices = new ArrayList<>();
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_VIRTUAL && ins instanceof ReferenceInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("LX/00Hv;") && mr.getName().equals("A04")
                        && mr.getReturnType().equals("Landroid/app/Notification;")) {
                    a04Indices.add(i);
                }
            }
        }
        if (a04Indices.isEmpty()) throw new IllegalStateException("No LX/00Hv.A04() calls found in LX/04wk.AOK");

        // Insert from highest index downward so lower indices remain invariant!
        // Since a04Indices after a05MoveIdx are > a05MoveIdx, insert after patching A04s > a05MoveIdx, or collect all ops sorted descending.
        int mainCount = 0;
        int summaryCount = 0;
        for (int j = a04Indices.size() - 1; j >= 0; j--) {
            int idx = a04Indices.get(j);
            BuilderInstruction ins = impl.getInstructions().get(idx);
            int targetReg = ((FiveRegisterInstruction) ins).getRegisterC();
            if (targetReg == builderReg) {
                if (idx <= a05MoveIdx) {
                    throw new IllegalStateException("builderReg A04() appeared before A05 at idx " + idx);
                }
                List<BuilderInstruction> hook = Arrays.asList(
                        new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0, targetReg),
                        new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, s0, 1,
                                methodRef(NOTIFICATION_GUARD, "processDirectBuilder",
                                        Collections.singletonList("LX/00Hv;"), "V"))
                );
                insertBeforePreservingLabels(impl, idx, hook);
                mainCount++;
            } else {
                List<BuilderInstruction> hook = Arrays.asList(
                        new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0, targetReg),
                        new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, s0, 1,
                                methodRef(NOTIFICATION_GUARD, "maskSummaryBuilder",
                                        Collections.singletonList("LX/00Hv;"), "V"))
                );
                if (idx > a05MoveIdx) {
                    insertBeforePreservingLabels(impl, idx, hook);
                } else {
                    // Track below a05MoveIdx? Patch attachThreadMeta FIRST if needed, or adjust a05MoveIdx += hook.size()
                    insertBeforePreservingLabels(impl, idx, hook);
                    a05MoveIdx += hook.size();
                }
                summaryCount++;
            }
        }

        List<BuilderInstruction> metaHook = Arrays.asList(
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0, builderReg),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 1, recordReg),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 2, recipientReg),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 3, threadIdReg),
                new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, s0, 4,
                        methodRef(NOTIFICATION_GUARD, "attachThreadMeta",
                                Arrays.asList("LX/00Hv;", "LX/030g;", "Ljava/lang/String;", "Ljava/lang/String;"), "V"))
        );
        insertBeforePreservingLabels(impl, a05MoveIdx + 1, metaHook);
        System.out.println("  -> Hook 6 (LX/04wk.AOK): builder=v" + builderReg + ", record=v" + recordReg
                + ", recipient=v" + recipientReg + ", threadId=v" + threadIdReg
                + ", mainA04=" + mainCount + ", summaryA04=" + summaryCount);
    }

    private static void patchNotifActionService(Method m, MutableMethodImplementation impl, int origLocals) {
        int s0 = origLocals;
        int p0 = origLocals + 4;
        int p1 = origLocals + 5;
        List<BuilderInstruction> insns = impl.getInstructions();

        int threadIdReg = -1;
        int sessionReg = -1;
        int hashCodeIdx = -1;
        int cleanupIdx = -1;

        for (int i = 0; i < insns.size() - 2; i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.CONST_STRING
                    && ((StringReference) ((ReferenceInstruction) ins).getReference()).getString().equals("thread_id")) {
                BuilderInstruction next = insns.get(i + 1);
                BuilderInstruction after = insns.get(i + 2);
                if (next instanceof ReferenceInstruction
                        && ((MethodReference) ((ReferenceInstruction) next).getReference()).getName().equals("getQueryParameter")
                        && after.getOpcode() == Opcode.MOVE_RESULT_OBJECT) {
                    threadIdReg = ((OneRegisterInstruction) after).getRegisterA();
                }
            }
            if (ins instanceof ReferenceInstruction && ((ReferenceInstruction) ins).getReference() instanceof MethodReference) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getName().equals("A0D") && mr.getReturnType().equals("Lcom/instagram/common/session/UserSession;")) {
                    BuilderInstruction next = insns.get(i + 1);
                    if (next.getOpcode() == Opcode.MOVE_RESULT_OBJECT) {
                        sessionReg = ((OneRegisterInstruction) next).getRegisterA();
                    }
                }
                if (threadIdReg != -1 && sessionReg != -1 && hashCodeIdx == -1
                        && mr.getDefiningClass().equals("Ljava/lang/String;") && mr.getName().equals("hashCode")) {
                    hashCodeIdx = i;
                }
                if (mr.getDefiningClass().equals("LX/07EU;") && mr.getName().equals("A01")) {
                    if (insns.get(i + 1).getOpcode() == Opcode.RETURN_VOID) {
                        cleanupIdx = i;
                    }
                }
            }
        }

        if (threadIdReg == -1 || sessionReg == -1 || hashCodeIdx == -1 || cleanupIdx == -1) {
            throw new IllegalStateException("Missing pattern in DirectNotificationActionService.onHandleIntent: "
                    + "threadIdReg=" + threadIdReg + ", sessionReg=" + sessionReg
                    + ", hashCodeIdx=" + hashCodeIdx + ", cleanupIdx=" + cleanupIdx);
        }

        Label cleanupLabel = impl.newLabelForIndex(cleanupIdx);
        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0, p0),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 1, p1),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 2, sessionReg),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 3, threadIdReg),
                new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, s0, 4,
                        methodRef(NOTIFICATION_GUARD, "handleServiceAction",
                                Arrays.asList("Landroid/content/Context;", "Landroid/content/Intent;",
                                        "Lcom/instagram/common/session/UserSession;", "Ljava/lang/String;"),
                                "Z")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT, s0),
                new BuilderInstruction21t(Opcode.IF_NEZ, s0, cleanupLabel)
        );
        insertBeforePreservingLabels(impl, hashCodeIdx, hook);
        System.out.println("  -> Hook 7 (DirectNotificationActionService): session=v" + sessionReg
                + ", threadId=v" + threadIdReg + " -> cleanupIdx=" + cleanupIdx);
    }

    private static void patchDmSeen(Method m, MutableMethodImplementation impl, int origLocals) {
        injectVoidGuardAtEntry(impl, origLocals, GHOST_MODE, "shouldBlockDmSeen");
        System.out.println("  -> Hook 8 (LX/0869.A0A)");
    }

    private static void patchTypingIndicator(Method m, MutableMethodImplementation impl, int origLocals) {
        injectVoidGuardAtEntry(impl, origLocals, GHOST_MODE, "shouldBlockTyping");
        System.out.println("  -> Hook 9 (LX/0Fox.A00)");
    }

    private static void patchProfileAvatar(Method m, MutableMethodImplementation impl, int origLocals) {
        int s0 = origLocals;
        List<BuilderInstruction> insns = impl.getInstructions();
        List<int[]> matches = new ArrayList<>(); // {setUrlIdx, viewReg, imgUrlReg}

        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_VIRTUAL && ins instanceof ReferenceInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("Lcom/instagram/common/ui/widget/imageview/IgImageView;")
                        && mr.getName().equals("setUrl")
                        && mr.getParameterTypes().size() == 1
                        && mr.getParameterTypes().get(0).toString().equals("LX/03kR;")) {
                    int viewReg = ((FiveRegisterInstruction) ins).getRegisterC();
                    int imgUrlReg = -1;
                    for (int k = i - 1; k >= Math.max(0, i - 25); k--) {
                        BuilderInstruction prev = insns.get(k);
                        if (prev.getOpcode() == Opcode.INVOKE_DIRECT_RANGE && prev instanceof ReferenceInstruction) {
                            MethodReference pmr = (MethodReference) ((ReferenceInstruction) prev).getReference();
                            if (pmr.getDefiningClass().equals("LX/03kR;") && pmr.getName().equals("<init>")) {
                                RegisterRangeInstruction rr = (RegisterRangeInstruction) prev;
                                if (rr.getRegisterCount() < 6) {
                                    throw new IllegalStateException("Unexpected LX/03kR.<init> regCount");
                                }
                                imgUrlReg = rr.getStartRegister() + 5;
                                break;
                            }
                        }
                    }
                    if (imgUrlReg == -1) {
                        throw new IllegalStateException("Preceding LX/03kR.<init> not found for setUrl at " + i);
                    }
                    matches.add(new int[]{i, viewReg, imgUrlReg});
                }
            }
        }
        if (matches.isEmpty()) throw new IllegalStateException("No IgImageView.setUrl(LX/03kR;) found in LX/0Apy.A0L");

        for (int j = matches.size() - 1; j >= 0; j--) {
            int[] pair = matches.get(j);
            int idx = pair[0];
            int viewReg = pair[1];
            int imgUrlReg = pair[2];
            List<BuilderInstruction> hook = Arrays.asList(
                    new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0, viewReg),
                    new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 1, imgUrlReg),
                    new BuilderInstruction21s(Opcode.CONST_16, s0 + 2, 0),
                    new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, s0, 3,
                            methodRef(MEDIA_DOWNLOADER, "attachAvatarLongClick",
                                    Arrays.asList("Landroid/view/View;", "Lcom/instagram/common/typedurl/ImageUrl;", "Ljava/lang/String;"),
                                    "V"))
            );
            insertBeforePreservingLabels(impl, idx + 1, hook);
        }
        System.out.println("  -> Hook 10 (LX/0Apy.A0L): hooked " + matches.size() + " setUrl calls");
    }

    private static void patchStoryAutoplay(Method m, MutableMethodImplementation impl, int origLocals) {
        injectBoolOverrideAtEntry(impl, origLocals, QUALITY_TWEAKS, "shouldDisableStoryAutoplay", true, true);
        System.out.println("  -> Hook 11 (LX/0JXN.A0F)");
    }

    private static void patchReelDownloadOptionGate(Method m, MutableMethodImplementation impl, int origLocals) {
        injectBoolOverrideAtEntry(impl, origLocals, MOD_CONFIG, "isDownloadEnabled", false, true);
        System.out.println("  -> Hook 12 (LX/0604.A07)");
    }

    private static void patchReelDownloadClick(Method m, MutableMethodImplementation impl, int origLocals) {
        List<BuilderInstruction> insns = impl.getInstructions();
        int k4oIdx = -1;
        int mediaReg = -1;
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_STATIC && ins instanceof ReferenceInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("LX/0K4O;") && mr.getName().equals("A00")) {
                    k4oIdx = i;
                    mediaReg = ((FiveRegisterInstruction) ins).getRegisterC();
                    break;
                }
            }
        }
        if (k4oIdx == -1) throw new IllegalStateException("LX/0K4O.A00 not found in LX/0AF9.A0B");

        int ctxReg = -1;
        for (int i = k4oIdx + 1; i < Math.min(insns.size(), k4oIdx + 15); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_VIRTUAL && ins instanceof ReferenceInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("LX/0N4B;") && mr.getName().equals("A00")) {
                    ctxReg = ((FiveRegisterInstruction) ins).getRegisterD();
                    break;
                }
            }
        }
        if (ctxReg == -1) throw new IllegalStateException("LX/0N4B.A00 not found after LX/0K4O.A00 in LX/0AF9.A0B");

        int constIdx = -1;
        int scratchReg = -1;
        for (int i = k4oIdx - 1; i >= Math.max(0, k4oIdx - 10); i--) {
            BuilderInstruction ins = insns.get(i);
            if (ins instanceof NarrowLiteralInstruction && ((NarrowLiteralInstruction) ins).getNarrowLiteral() == 0x2800c) {
                BuilderInstruction mrObj = insns.get(i + 2);
                if (mrObj.getOpcode() != Opcode.MOVE_RESULT_OBJECT) {
                    throw new IllegalStateException("Expected move-result-object after 0x2800c lookup");
                }
                constIdx = i;
                scratchReg = ((OneRegisterInstruction) mrObj).getRegisterA();
                break;
            }
        }
        if (constIdx == -1 || ctxReg > 15 || mediaReg > 15 || scratchReg > 15) {
            throw new IllegalStateException("Bad registers in LX/0AF9.A0B: constIdx=" + constIdx
                    + ", ctxReg=" + ctxReg + ", mediaReg=" + mediaReg + ", scratchReg=" + scratchReg);
        }

        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0,
                        methodRef(MOD_CONFIG, "isDownloadEnabled", Collections.emptyList(), "Z")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT, scratchReg),
                new BuilderInstruction10x(Opcode.NOP), // replaced with IF_EQZ(scratchReg, origConst)
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, ctxReg, mediaReg, 0, 0, 0,
                        methodRef(MEDIA_DOWNLOADER, "onReelDownloadClick",
                                Arrays.asList("Landroid/content/Context;", "LX/05uN;"), "V")),
                new BuilderInstruction10x(Opcode.RETURN_VOID)
        );
        insertBeforePreservingLabels(impl, constIdx, hook);
        Label origLabel = impl.newLabelForIndex(constIdx + hook.size());
        impl.replaceInstruction(constIdx + 2, new BuilderInstruction21t(Opcode.IF_EQZ, scratchReg, origLabel));
        System.out.println("  -> Hook 13 (LX/0AF9.A0B): ctx=v" + ctxReg + ", media=v" + mediaReg + ", scratch=v" + scratchReg);
    }

    private static void patchFeedMenuBuilder(Method m, MutableMethodImplementation impl, int origLocals) {
        if (origLocals < 3) throw new IllegalStateException("Need >=3 locals in LX/03z9.A07");
        int mediaParamReg = paramReg(m, origLocals, 0); // p1 (after this)
        int builderParamReg = paramReg(m, origLocals, 3); // p4 (LX/0gIt;)
        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 0, builderParamReg),
                new BuilderInstruction11n(Opcode.CONST_4, 1, 0),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 2, mediaParamReg),
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, 0, 1, 2, 0, 0,
                        methodRef(MEDIA_DOWNLOADER, "maybeAddFeedMenuOption",
                                Arrays.asList("LX/0gIt;", "Landroid/content/Context;", "LX/05uN;"), "V"))
        );
        prependAtZero(impl, hook);
        System.out.println("  -> Hook 14 (LX/03z9.A07): builder=v" + builderParamReg + ", media=v" + mediaParamReg);
    }

    private static void patchCommentLongPress(Method m, MutableMethodImplementation impl, int origLocals) {
        List<BuilderInstruction> insns = impl.getInstructions();
        int glnIdx = -1;
        int handlerReg = -1, str1Reg = -1, str2Reg = -1, floatReg = -1;
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_INTERFACE && ins instanceof FiveRegisterInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("LX/14AL;") && mr.getName().equals("GLN")) {
                    FiveRegisterInstruction fi = (FiveRegisterInstruction) ins;
                    handlerReg = fi.getRegisterC();
                    str1Reg = fi.getRegisterD();
                    str2Reg = fi.getRegisterE();
                    floatReg = fi.getRegisterF();
                    glnIdx = i;
                    break;
                }
            }
        }
        if (glnIdx == -1) throw new IllegalStateException("LX/14AL.GLN not found in " + m.getDefiningClass());

        int commentReg = -1;
        for (int i = glnIdx - 1; i >= Math.max(0, glnIdx - 8); i--) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.IGET_OBJECT && ins instanceof TwoRegisterInstruction) {
                FieldReference fr = (FieldReference) ((ReferenceInstruction) ins).getReference();
                if (fr.getDefiningClass().equals("LX/0Drx;")) {
                    commentReg = ((TwoRegisterInstruction) ins).getRegisterB();
                    break;
                }
            }
        }
        if (commentReg == -1 || commentReg > 15 || handlerReg > 15 || str1Reg > 15 || str2Reg > 15 || floatReg > 15) {
            throw new IllegalStateException("Bad comment long-press regs in " + m.getDefiningClass());
        }

        int freeReg = 6;
        if (freeReg >= origLocals) {
            throw new IllegalStateException("freeReg out of bounds for origLocals=" + origLocals);
        }
        // Assert freeReg is not used between glnIdx and end of method (falls straight to return-void).
        for (int k = glnIdx + 1; k < insns.size(); k++) {
            BuilderInstruction after = insns.get(k);
            if (readsRegister(after, freeReg)) {
                throw new IllegalStateException("Register v" + freeReg + " unexpectedly read after GLN at " + k);
            }
        }

        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 5, commentReg, handlerReg, str1Reg, str2Reg, floatReg,
                        methodRef(COMMENT_TOOLS, "handleCommentLongPress",
                                Arrays.asList("LX/0Drx;", "LX/14AL;", "Ljava/lang/String;", "Ljava/lang/String;", "F"),
                                "Z")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT, freeReg),
                new BuilderInstruction10x(Opcode.NOP), // replaced with IF_EQZ(freeReg, glnLabel)
                new BuilderInstruction10x(Opcode.RETURN_VOID)
        );
        insertBeforePreservingLabels(impl, glnIdx, hook);
        Label glnLabel = impl.newLabelForIndex(glnIdx + hook.size());
        impl.replaceInstruction(glnIdx + 2, new BuilderInstruction21t(Opcode.IF_EQZ, freeReg, glnLabel));
        System.out.println("  -> Hook 15 (" + m.getDefiningClass() + ".onLongPress): comment=v" + commentReg + ", handler=v" + handlerReg);
    }

    private static void patchStoryDialogArray(Method m, MutableMethodImplementation impl, int origLocals) {
        int p0 = paramReg(m, origLocals, 0);
        int p2 = paramReg(m, origLocals, 2);
        int p3 = paramReg(m, origLocals, 3);
        if (p0 > 15 || p2 > 15 || p3 > 15) {
            throw new IllegalStateException("Expected narrow parameter regs in LX/0jpJ.A01");
        }
        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, p3, 0, 0, 0, 0,
                        methodRef(MEDIA_DOWNLOADER, "appendStoryOptionToArray",
                                Collections.singletonList("[Ljava/lang/CharSequence;"), "[Ljava/lang/CharSequence;")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p3),
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, p0, p2, p3, 0, 0,
                        methodRef(MEDIA_DOWNLOADER, "wrapStoryClickListener",
                                Arrays.asList("Landroid/content/DialogInterface$OnClickListener;", "LX/0jpJ;", "[Ljava/lang/CharSequence;"),
                                "Landroid/content/DialogInterface$OnClickListener;")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, p0)
        );
        prependAtZero(impl, hook);
        System.out.println("  -> Hook 16a (LX/0jpJ.A01): p0=v" + p0 + ", p2=v" + p2 + ", p3=v" + p3);
    }

    private static void patchStorySheetOption(Method m, MutableMethodImplementation impl, int origLocals) {
        int s0 = origLocals;
        List<BuilderInstruction> insns = impl.getInstructions();
        int a0yIdx = -1;
        int jpjReg = -1;
        int builderReg = -1;
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_VIRTUAL && ins instanceof FiveRegisterInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("LX/0jpJ;") && mr.getName().equals("A0y")) {
                    a0yIdx = i;
                    jpjReg = ((FiveRegisterInstruction) ins).getRegisterC();
                    for (int k = i - 1; k >= Math.max(0, i - 15); k--) {
                        BuilderInstruction prev = insns.get(k);
                        if (prev.getOpcode() == Opcode.INVOKE_VIRTUAL && prev instanceof FiveRegisterInstruction) {
                            MethodReference pmr = (MethodReference) ((ReferenceInstruction) prev).getReference();
                            if (pmr.getDefiningClass().equals("LX/0U9b;") && (pmr.getName().equals("A0C") || pmr.getName().equals("A0B"))) {
                                builderReg = ((FiveRegisterInstruction) prev).getRegisterC();
                                break;
                            }
                        }
                    }
                    break;
                }
            }
        }
        if (a0yIdx == -1 || jpjReg == -1 || builderReg == -1) {
            throw new IllegalStateException("Missing pattern in LX/0jpJ.A0u: a0y=" + a0yIdx + ", builder=" + builderReg);
        }
        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0, builderReg),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, s0 + 1, jpjReg),
                new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, s0, 2,
                        methodRef(MEDIA_DOWNLOADER, "addStorySheetOption",
                                Arrays.asList("LX/0U9b;", "LX/0jpJ;"), "V"))
        );
        insertBeforePreservingLabels(impl, a0yIdx, hook);
        System.out.println("  -> Hook 16b (LX/0jpJ.A0u): builder=v" + builderReg + ", jpj=v" + jpjReg);
    }

    private static void patchStoryGItSheet(Method m, MutableMethodImplementation impl, int origLocals) {
        int p0 = paramReg(m, origLocals, 0);
        int p1 = paramReg(m, origLocals, 1);
        int p2 = paramReg(m, origLocals, 2);
        int p3 = paramReg(m, origLocals, 3);
        if (p0 > 15 || p1 > 15 || p2 > 15 || p3 > 15) {
            throw new IllegalStateException("Expected narrow parameter regs in LX/0jpJ.A0F");
        }
        List<BuilderInstruction> hook = Collections.singletonList(
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 4, p0, p1, p2, p3, 0,
                        methodRef(MEDIA_DOWNLOADER, "addStoryGItOption",
                                Arrays.asList("Landroid/content/Context;", "LX/0gIt;",
                                        "Lcom/instagram/model/reels/ReelItem;", "LX/0jpJ;"),
                                "V"))
        );
        prependAtZero(impl, hook);
        System.out.println("  -> Hook 16c (LX/0jpJ.A0F): ctx=v" + p0 + ", gIt=v" + p1 + ", item=v" + p2 + ", jpj=v" + p3);
    }

    private static void patchStoryRecordHelper(Method m, MutableMethodImplementation impl, int origLocals) {
        prependAtZero(impl, Collections.singletonList(
                invokeStatic1(origLocals, methodRef(MEDIA_DOWNLOADER, "recordActiveStory",
                        Collections.singletonList("LX/0jpJ;"), "V"))
        ));
        System.out.println("  -> Hook 16d (LX/0jpJ.A0y): this=v" + origLocals);
    }

    private static void patchStoryHelperCreation(Method m, MutableMethodImplementation impl, int origLocals) {
        List<BuilderInstruction> insns = impl.getInstructions();
        int count = 0;
        for (int i = insns.size() - 1; i >= 0; i--) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.RETURN_OBJECT) {
                int retReg = ((OneRegisterInstruction) ins).getRegisterA();
                insertBeforePreservingLabels(impl, i, Collections.singletonList(
                        invokeStatic1(retReg, methodRef(MEDIA_DOWNLOADER, "recordActiveStory",
                                Collections.singletonList("LX/0jpJ;"), "V"))
                ));
                count++;
            }
        }
        if (count == 0) throw new IllegalStateException("No return-object found in LX/050Q.A01");
        System.out.println("  -> Hook 17 (LX/050Q.A01): hooked " + count + " return sites");
    }

    private static void patchStoryU9bDialogInit(Method m, MutableMethodImplementation impl, int origLocals) {
        int u9bReg = paramReg(m, origLocals, 0);
        List<BuilderInstruction> insns = impl.getInstructions();
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (ins.getOpcode() == Opcode.INVOKE_DIRECT && ins instanceof ReferenceInstruction) {
                MethodReference mr = (MethodReference) ((ReferenceInstruction) ins).getReference();
                if (mr.getDefiningClass().equals("Ljava/lang/Object;") && mr.getName().equals("<init>")) {
                    insertBeforePreservingLabels(impl, i + 1, Collections.singletonList(
                            invokeStatic1(u9bReg, methodRef(MEDIA_DOWNLOADER, "maybeAddStoryU9bOption",
                                    Collections.singletonList("LX/0U9b;"), "V"))
                    ));
                    System.out.println("  -> Hook 18 (LX/0hMA.<init>): u9b=v" + u9bReg);
                    return;
                }
            }
        }
        throw new IllegalStateException("Object.<init> not found in LX/0hMA.<init>");
    }

    private static void patchProfileFollowBadge(Method m, MutableMethodImplementation impl, int origLocals) {
        if (origLocals < 3) throw new IllegalStateException("Need >=3 locals in LX/0Apy.A0E");
        int sessReg = paramReg(m, origLocals, 3);
        int pc6Reg = paramReg(m, origLocals, 6);
        int userReg = paramReg(m, origLocals, 11);
        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 0, sessReg),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 1, pc6Reg),
                new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 2, userReg),
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, 0, 1, 2, 0, 0,
                        methodRef(FOLLOW_BADGE, "onBindFollowSection",
                                Arrays.asList("Lcom/instagram/common/session/UserSession;", "LX/0Pc6;", "LX/05lX;"),
                                "V"))
        );
        prependAtZero(impl, hook);
        System.out.println("  -> Hook 19 (LX/0Apy.A0E): sess=v" + sessReg + ", pc6=v" + pc6Reg + ", user=v" + userReg);
    }

    private static void patchProfileHeaderBinder(Method m, MutableMethodImplementation impl, int origLocals) {
        if (origLocals < 4) throw new IllegalStateException("Need >=4 locals in LX/0Bl5.bindView");
        int thisReg = origLocals;
        int viewTypeReg = paramReg(m, origLocals, 0);
        int viewReg = paramReg(m, origLocals, 1);
        int modelReg = paramReg(m, origLocals, 2);

        List<Integer> retIndices = findOpcodeIndices(impl, Opcode.RETURN_VOID);
        if (retIndices.isEmpty()) throw new IllegalStateException("No return-void in LX/0Bl5.bindView");

        for (int j = retIndices.size() - 1; j >= 0; j--) {
            List<BuilderInstruction> hook = Arrays.asList(
                    new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 0, thisReg),
                    new BuilderInstruction22x(Opcode.MOVE_FROM16, 1, viewTypeReg),
                    new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 2, viewReg),
                    new BuilderInstruction22x(Opcode.MOVE_OBJECT_FROM16, 3, modelReg),
                    new BuilderInstruction35c(Opcode.INVOKE_STATIC, 4, 0, 1, 2, 3, 0,
                            methodRef(FOLLOW_BADGE, "onBindHeaderView",
                                    Arrays.asList("LX/0Bl5;", "I", "Landroid/view/View;", "Ljava/lang/Object;"),
                                    "V"))
            );
            insertBeforePreservingLabels(impl, retIndices.get(j), hook);
        }
        System.out.println("  -> Hook 20 (LX/0Bl5.bindView): retSites=" + retIndices.size());
    }

    private static void patchTigonSetupHeaders(Method m, MutableMethodImplementation impl, int origLocals) {
        int p1 = paramReg(m, origLocals, 0);
        List<Integer> retIndices = findOpcodeIndices(impl, Opcode.RETURN_VOID);
        if (retIndices.isEmpty()) throw new IllegalStateException("No return-void in TigonServiceLayer.setupHeaders");

        MethodReference ref = methodRef(UNFOLLOWER_TRACKER, "captureRequestAuth",
                Collections.singletonList("LX/06uU;"), "V");
        for (int j = retIndices.size() - 1; j >= 0; j--) {
            insertBeforePreservingLabels(impl, retIndices.get(j),
                    Collections.singletonList(invokeStatic1(p1, ref)));
        }
        System.out.println("  -> Hook 21 (TigonServiceLayer.setupHeaders): p1=v" + p1 + ", retSites=" + retIndices.size());
    }

    private static void patchTigonAuthHandler(Method m, MutableMethodImplementation impl, int origLocals) {
        int p1 = paramReg(m, origLocals, 0);
        if (p1 > 15) throw new IllegalStateException("Expected p1 <= 15 in IGTigonAuthHandler.getAllHeaders, got v" + p1);
        List<Integer> retIndices = findOpcodeIndices(impl, Opcode.RETURN_OBJECT);
        if (retIndices.isEmpty()) throw new IllegalStateException("No return-object in IGTigonAuthHandler.getAllHeaders");

        MethodReference ref = methodRef(UNFOLLOWER_TRACKER, "captureAuthHeaders",
                Arrays.asList("Ljava/lang/String;", "Ljava/util/Map;"), "V");
        List<BuilderInstruction> insns = impl.getInstructions();
        for (int j = retIndices.size() - 1; j >= 0; j--) {
            int idx = retIndices.get(j);
            int retReg = ((OneRegisterInstruction) insns.get(idx)).getRegisterA();
            if (retReg > 15) throw new IllegalStateException("Expected retReg <= 15 in getAllHeaders, got v" + retReg);
            insertBeforePreservingLabels(impl, idx, Collections.singletonList(
                    new BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, p1, retReg, 0, 0, 0, ref)
            ));
        }
        System.out.println("  -> Hook 22 (IGTigonAuthHandler.getAllHeaders): p1=v" + p1 + ", retSites=" + retIndices.size());
    }

    private static void patchTigonResponseStarted(Method m, MutableMethodImplementation impl, int origLocals) {
        int p0 = origLocals;
        int p1 = paramReg(m, origLocals, 0);
        int p2 = paramReg(m, origLocals, 1);
        if (p0 > 15 || p1 > 15 || p2 > 15) throw new IllegalStateException("Expected p0..p2 <= 15 in LX/06uV.A00");
        List<Integer> retIndices = findOpcodeIndices(impl, Opcode.RETURN_VOID);
        if (retIndices.isEmpty()) throw new IllegalStateException("No return-void in LX/06uV.A00");

        MethodReference ref = methodRef(UNFOLLOWER_TRACKER, "onResponseStarted",
                Arrays.asList("Ljava/lang/Object;", "LX/06AA;", "LX/06uU;"), "V");
        for (int j = retIndices.size() - 1; j >= 0; j--) {
            insertBeforePreservingLabels(impl, retIndices.get(j), Collections.singletonList(
                    new BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, p0, p1, p2, 0, 0, ref)
            ));
        }
        System.out.println("  -> Hook 23a (LX/06uV.A00): p0=v" + p0 + ", p1=v" + p1 + ", p2=v" + p2);
    }

    private static void patchTigonResponseBody(Method m, MutableMethodImplementation impl, int origLocals) {
        int p0 = origLocals;
        int p1 = paramReg(m, origLocals, 0);
        int p2 = paramReg(m, origLocals, 1);
        if (p0 > 15 || p1 > 15 || p2 > 15) throw new IllegalStateException("Expected p0..p2 <= 15 in LX/06uV.A06");
        MethodReference ref = methodRef(UNFOLLOWER_TRACKER, "onResponseBody",
                Arrays.asList("Ljava/lang/Object;", "LX/06uU;", "Ljava/nio/ByteBuffer;"), "V");
        prependAtZero(impl, Collections.singletonList(
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 3, p0, p1, p2, 0, 0, ref)
        ));
        System.out.println("  -> Hook 23b (LX/06uV.A06): p0=v" + p0 + ", p1=v" + p1 + ", p2=v" + p2);
    }

    private static void patchTigonResponseComplete(Method m, MutableMethodImplementation impl, int origLocals) {
        int p0 = origLocals;
        int p1 = paramReg(m, origLocals, 0);
        if (p0 > 15 || p1 > 15) throw new IllegalStateException("Expected p0,p1 <= 15 in LX/06uV.A03");
        List<Integer> retIndices = findOpcodeIndices(impl, Opcode.RETURN_VOID);
        if (retIndices.isEmpty()) throw new IllegalStateException("No return-void in LX/06uV.A03");
        MethodReference ref = methodRef(UNFOLLOWER_TRACKER, "onResponseComplete",
                Arrays.asList("Ljava/lang/Object;", "LX/06uU;"), "V");
        for (int j = retIndices.size() - 1; j >= 0; j--) {
            insertBeforePreservingLabels(impl, retIndices.get(j), Collections.singletonList(
                    new BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, p0, p1, 0, 0, 0, ref)
            ));
        }
        System.out.println("  -> Hook 23c (LX/06uV.A03): p0=v" + p0 + ", p1=v" + p1);
    }

    private static void patchTigonResponseError(Method m, MutableMethodImplementation impl, int origLocals) {
        int p0 = origLocals;
        int p1 = paramReg(m, origLocals, 0);
        if (p0 > 15 || p1 > 15) throw new IllegalStateException("Expected p0,p1 <= 15 in LX/06uV.A05");
        List<Integer> retIndices = findOpcodeIndices(impl, Opcode.RETURN_VOID);
        if (retIndices.isEmpty()) throw new IllegalStateException("No return-void in LX/06uV.A05");
        MethodReference ref = methodRef(UNFOLLOWER_TRACKER, "onResponseError",
                Arrays.asList("Ljava/lang/Object;", "LX/06uU;"), "V");
        for (int j = retIndices.size() - 1; j >= 0; j--) {
            insertBeforePreservingLabels(impl, retIndices.get(j), Collections.singletonList(
                    new BuilderInstruction35c(Opcode.INVOKE_STATIC, 2, p0, p1, 0, 0, 0, ref)
            ));
        }
        System.out.println("  -> Hook 23d (LX/06uV.A05): p0=v" + p0 + ", p1=v" + p1);
    }

    private static List<Integer> findOpcodeIndices(MutableMethodImplementation impl, Opcode target) {
        List<Integer> out = new ArrayList<>();
        List<BuilderInstruction> insns = impl.getInstructions();
        for (int i = 0; i < insns.size(); i++) {
            if (insns.get(i).getOpcode() == target) {
                out.add(i);
            }
        }
        return out;
    }

    // ==================== Entry / Label / Register Helpers ====================

    private static void injectVoidGuardAtEntry(MutableMethodImplementation impl, int origLocals, String cls, String methodName) {
        if (origLocals < 1) throw new IllegalStateException("Need >=1 local register for void guard");
        Label allow = impl.newLabelForIndex(0);
        List<BuilderInstruction> hook = Arrays.asList(
                new BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0,
                        methodRef(cls, methodName, Collections.emptyList(), "Z")),
                new BuilderInstruction11x(Opcode.MOVE_RESULT, 0),
                new BuilderInstruction21t(Opcode.IF_EQZ, 0, allow),
                new BuilderInstruction10x(Opcode.RETURN_VOID)
        );
        prependAtZero(impl, hook);
    }

    private static void injectBoolOverrideAtEntry(
            MutableMethodImplementation impl, int origLocals, String cls, String methodName,
            boolean takeFalseArg, boolean returnTrueWhenTriggered) {
        if (origLocals < 1) throw new IllegalStateException("Need >=1 local register for bool override");
        Label allow = impl.newLabelForIndex(0);
        List<BuilderInstruction> hook = new ArrayList<>();
        if (takeFalseArg) {
            hook.add(new BuilderInstruction11n(Opcode.CONST_4, 0, 0));
            hook.add(new BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, 0, 0, 0, 0, 0,
                    methodRef(cls, methodName, Collections.singletonList("Z"), "Z")));
        } else {
            hook.add(new BuilderInstruction35c(Opcode.INVOKE_STATIC, 0, 0, 0, 0, 0, 0,
                    methodRef(cls, methodName, Collections.emptyList(), "Z")));
        }
        hook.add(new BuilderInstruction11x(Opcode.MOVE_RESULT, 0));
        hook.add(new BuilderInstruction21t(Opcode.IF_EQZ, 0, allow));
        hook.add(new BuilderInstruction11n(Opcode.CONST_4, 0, returnTrueWhenTriggered ? 1 : 0));
        hook.add(new BuilderInstruction11x(Opcode.RETURN, 0));
        prependAtZero(impl, hook);
    }

    private static BuilderInstruction invokeStatic1(int reg, MethodReference ref) {
        if (reg <= 15) {
            return new BuilderInstruction35c(Opcode.INVOKE_STATIC, 1, reg, 0, 0, 0, 0, ref);
        }
        return new BuilderInstruction3rc(Opcode.INVOKE_STATIC_RANGE, reg, 1, ref);
    }

    private static void prependAtZero(MutableMethodImplementation impl, List<BuilderInstruction> hook) {
        for (int i = 0; i < hook.size(); i++) {
            impl.addInstruction(i, hook.get(i));
        }
    }

    private static void insertBeforePreservingLabels(
            MutableMethodImplementation impl, int idx, List<BuilderInstruction> hook) {
        if (idx >= impl.getInstructions().size()) {
            for (BuilderInstruction ins : hook) {
                impl.addInstruction(ins);
            }
            return;
        }
        BuilderInstruction orig = impl.getInstructions().get(idx);
        BuilderInstruction origClone = cloneInstruction(orig);
        impl.replaceInstruction(idx, hook.get(0));
        for (int i = 1; i < hook.size(); i++) {
            impl.addInstruction(idx + i, hook.get(i));
        }
        impl.addInstruction(idx + hook.size(), origClone);
    }

    private static MethodReference methodRef(String cls, String name, List<String> params, String ret) {
        return new ImmutableMethodReference(cls, name, params, ret);
    }

    private static int countParamRegisters(Method m) {
        int count = AccessFlags.STATIC.isSet(m.getAccessFlags()) ? 0 : 1;
        for (MethodParameter p : m.getParameters()) {
            String t = p.getType();
            count += ("J".equals(t) || "D".equals(t)) ? 2 : 1;
        }
        return count;
    }

    private static int paramReg(Method m, int locals, int logicalIndexExcludingThis) {
        int r = locals + (AccessFlags.STATIC.isSet(m.getAccessFlags()) ? 0 : 1);
        List<? extends MethodParameter> params = m.getParameters();
        for (int i = 0; i < logicalIndexExcludingThis; i++) {
            String t = params.get(i).getType();
            r += ("J".equals(t) || "D".equals(t)) ? 2 : 1;
        }
        return r;
    }

    private static MutableMethodImplementation prepareImplementation(
            Method m, MethodImplementation origImpl, int origLocals, int extra) {
        if (extra == 0) {
            return new MutableMethodImplementation(origImpl);
        }
        if (origLocals < 16) {
            throw new IllegalStateException("Cannot safely bump locals when origLocals=" + origLocals + " (< 16) in " + m.getName());
        }
        if (origImpl.getRegisterCount() + extra > 255) {
            throw new IllegalStateException("Register count exceeds 255 in " + m.getName());
        }
        List<DebugItem> shiftedDebug = new ArrayList<>();
        for (DebugItem di : origImpl.getDebugItems()) {
            if (di instanceof StartLocal) {
                StartLocal sl = (StartLocal) di;
                int reg = sl.getRegister();
                shiftedDebug.add(reg >= origLocals
                        ? new ImmutableStartLocal(sl.getCodeAddress(), reg + extra, sl.getName(), sl.getType(), sl.getSignature())
                        : sl);
            } else if (di instanceof EndLocal) {
                EndLocal el = (EndLocal) di;
                int reg = el.getRegister();
                shiftedDebug.add(reg >= origLocals
                        ? new ImmutableEndLocal(el.getCodeAddress(), reg + extra, el.getName(), el.getType(), el.getSignature())
                        : el);
            } else if (di instanceof RestartLocal) {
                RestartLocal rl = (RestartLocal) di;
                int reg = rl.getRegister();
                shiftedDebug.add(reg >= origLocals
                        ? new ImmutableRestartLocal(rl.getCodeAddress(), reg + extra, rl.getName(), rl.getType(), rl.getSignature())
                        : rl);
            } else {
                shiftedDebug.add(di);
            }
        }
        MethodImplementation widened = new MethodImplementation() {
            @Override public int getRegisterCount() { return origImpl.getRegisterCount() + extra; }
            @Override public Iterable<? extends Instruction> getInstructions() { return origImpl.getInstructions(); }
            @Override public List<? extends TryBlock<? extends ExceptionHandler>> getTryBlocks() { return origImpl.getTryBlocks(); }
            @Override public Iterable<? extends DebugItem> getDebugItems() { return shiftedDebug; }
        };
        MutableMethodImplementation mut = new MutableMethodImplementation(widened);
        List<BuilderInstruction> insns = mut.getInstructions();
        for (int i = 0; i < insns.size(); i++) {
            BuilderInstruction ins = insns.get(i);
            if (!(ins instanceof BuilderSwitchPayload) && !(ins instanceof ArrayPayload)) {
                BuilderInstruction shifted = shiftRegistersIfNeeded(ins, origLocals, extra);
                if (shifted != null) {
                    mut.replaceInstruction(i, shifted);
                }
            }
        }
        return mut;
    }

    private static BuilderInstruction shiftRegistersIfNeeded(BuilderInstruction ins, int origLocals, int extra) {
        if (!usesAtOrAbove(ins, origLocals)) return null;
        return rebuildWithShift(ins, origLocals, extra);
    }

    private static BuilderInstruction cloneInstruction(BuilderInstruction ins) {
        return rebuildWithShift(ins, Integer.MAX_VALUE, 0);
    }

    private static int sh(int r, int threshold, int extra, int maxAllowed) {
        int res = (r >= threshold) ? (r + extra) : r;
        if (res > maxAllowed) {
            throw new IllegalStateException("Register " + res + " overflows max " + maxAllowed);
        }
        return res;
    }

    private static boolean usesAtOrAbove(BuilderInstruction ins, int threshold) {
        if (ins instanceof RegisterRangeInstruction) {
            RegisterRangeInstruction rr = (RegisterRangeInstruction) ins;
            int s = rr.getStartRegister();
            int c = rr.getRegisterCount();
            if (c > 0 && s < threshold && s + c > threshold) {
                throw new IllegalStateException("Range instruction straddles locals & params: start=" + s + ", count=" + c + ", locals=" + threshold);
            }
            return c > 0 && s >= threshold;
        }
        if (ins instanceof FiveRegisterInstruction) {
            FiveRegisterInstruction f = (FiveRegisterInstruction) ins;
            int c = f.getRegisterCount();
            return (c >= 1 && f.getRegisterC() >= threshold)
                    || (c >= 2 && f.getRegisterD() >= threshold)
                    || (c >= 3 && f.getRegisterE() >= threshold)
                    || (c >= 4 && f.getRegisterF() >= threshold)
                    || (c >= 5 && f.getRegisterG() >= threshold);
        }
        if (ins instanceof ThreeRegisterInstruction) {
            ThreeRegisterInstruction t = (ThreeRegisterInstruction) ins;
            return t.getRegisterA() >= threshold || t.getRegisterB() >= threshold || t.getRegisterC() >= threshold;
        }
        if (ins instanceof TwoRegisterInstruction) {
            TwoRegisterInstruction t = (TwoRegisterInstruction) ins;
            return t.getRegisterA() >= threshold || t.getRegisterB() >= threshold;
        }
        if (ins instanceof OneRegisterInstruction) {
            return ((OneRegisterInstruction) ins).getRegisterA() >= threshold;
        }
        return false;
    }

    private static BuilderInstruction rebuildWithShift(BuilderInstruction ins, int th, int ex) {
        Opcode op = ins.getOpcode();
        Format fmt = op.format;
        switch (fmt) {
            case Format10x: return new BuilderInstruction10x(op);
            case Format10t: return new BuilderInstruction10t(op, ((BuilderOffsetInstruction) ins).getTarget());
            case Format20t: return new BuilderInstruction20t(op, ((BuilderOffsetInstruction) ins).getTarget());
            case Format30t: return new BuilderInstruction30t(op, ((BuilderOffsetInstruction) ins).getTarget());
            case Format20bc:
                return new BuilderInstruction20bc(op, ((VerificationErrorInstruction) ins).getVerificationError(),
                        ((ReferenceInstruction) ins).getReference());
            case Format11n:
                return new BuilderInstruction11n(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 15),
                        ((NarrowLiteralInstruction) ins).getNarrowLiteral());
            case Format11x:
                return new BuilderInstruction11x(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255));
            case Format12x:
                return new BuilderInstruction12x(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 15),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 15));
            case Format21c:
                return new BuilderInstruction21c(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((ReferenceInstruction) ins).getReference());
            case Format21ih:
                return new BuilderInstruction21ih(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((NarrowLiteralInstruction) ins).getNarrowLiteral());
            case Format21lh:
                return new BuilderInstruction21lh(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((WideLiteralInstruction) ins).getWideLiteral());
            case Format21s:
                return new BuilderInstruction21s(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((NarrowLiteralInstruction) ins).getNarrowLiteral());
            case Format21t:
                return new BuilderInstruction21t(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((BuilderOffsetInstruction) ins).getTarget());
            case Format22b:
                return new BuilderInstruction22b(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 255),
                        ((NarrowLiteralInstruction) ins).getNarrowLiteral());
            case Format22c:
                return new BuilderInstruction22c(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 15),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 15),
                        ((ReferenceInstruction) ins).getReference());
            case Format22cs:
                return new BuilderInstruction22cs(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 15),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 15),
                        ((FieldOffsetInstruction) ins).getFieldOffset());
            case Format22s:
                return new BuilderInstruction22s(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 15),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 15),
                        ((NarrowLiteralInstruction) ins).getNarrowLiteral());
            case Format22t:
                return new BuilderInstruction22t(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 15),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 15),
                        ((BuilderOffsetInstruction) ins).getTarget());
            case Format22x:
                return new BuilderInstruction22x(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 65535));
            case Format23x:
                return new BuilderInstruction23x(op,
                        sh(((ThreeRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        sh(((ThreeRegisterInstruction) ins).getRegisterB(), th, ex, 255),
                        sh(((ThreeRegisterInstruction) ins).getRegisterC(), th, ex, 255));
            case Format31c:
                return new BuilderInstruction31c(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((ReferenceInstruction) ins).getReference());
            case Format31i:
                return new BuilderInstruction31i(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((NarrowLiteralInstruction) ins).getNarrowLiteral());
            case Format31t:
                return new BuilderInstruction31t(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((BuilderOffsetInstruction) ins).getTarget());
            case Format32x:
                return new BuilderInstruction32x(op,
                        sh(((TwoRegisterInstruction) ins).getRegisterA(), th, ex, 65535),
                        sh(((TwoRegisterInstruction) ins).getRegisterB(), th, ex, 65535));
            case Format35c: {
                FiveRegisterInstruction f = (FiveRegisterInstruction) ins;
                int cnt = f.getRegisterCount();
                return new BuilderInstruction35c(op, cnt,
                        cnt >= 1 ? sh(f.getRegisterC(), th, ex, 15) : 0,
                        cnt >= 2 ? sh(f.getRegisterD(), th, ex, 15) : 0,
                        cnt >= 3 ? sh(f.getRegisterE(), th, ex, 15) : 0,
                        cnt >= 4 ? sh(f.getRegisterF(), th, ex, 15) : 0,
                        cnt >= 5 ? sh(f.getRegisterG(), th, ex, 15) : 0,
                        ((ReferenceInstruction) ins).getReference());
            }
            case Format3rc: {
                RegisterRangeInstruction rr = (RegisterRangeInstruction) ins;
                int start = rr.getStartRegister();
                int cnt = rr.getRegisterCount();
                int newStart = (cnt > 0 && start >= th) ? (start + ex) : start;
                if (newStart > 65535) throw new IllegalStateException("3rc start overflow: " + newStart);
                return new BuilderInstruction3rc(op, newStart, cnt, ((ReferenceInstruction) ins).getReference());
            }
            case Format45cc: {
                FiveRegisterInstruction f = (FiveRegisterInstruction) ins;
                DualReferenceInstruction d = (DualReferenceInstruction) ins;
                int cnt = f.getRegisterCount();
                return new BuilderInstruction45cc(op, cnt,
                        cnt >= 1 ? sh(f.getRegisterC(), th, ex, 15) : 0,
                        cnt >= 2 ? sh(f.getRegisterD(), th, ex, 15) : 0,
                        cnt >= 3 ? sh(f.getRegisterE(), th, ex, 15) : 0,
                        cnt >= 4 ? sh(f.getRegisterF(), th, ex, 15) : 0,
                        cnt >= 5 ? sh(f.getRegisterG(), th, ex, 15) : 0,
                        d.getReference(), d.getReference2());
            }
            case Format4rcc: {
                RegisterRangeInstruction rr = (RegisterRangeInstruction) ins;
                DualReferenceInstruction d = (DualReferenceInstruction) ins;
                int start = rr.getStartRegister();
                int cnt = rr.getRegisterCount();
                int newStart = (cnt > 0 && start >= th) ? (start + ex) : start;
                return new BuilderInstruction4rcc(op, newStart, cnt, d.getReference(), d.getReference2());
            }
            case Format51l:
                return new BuilderInstruction51l(op, sh(((OneRegisterInstruction) ins).getRegisterA(), th, ex, 255),
                        ((WideLiteralInstruction) ins).getWideLiteral());
            default:
                throw new IllegalStateException("Unsupported instruction format for shift/clone: " + fmt);
        }
    }

    private static boolean readsRegister(BuilderInstruction ins, int reg) {
        if (ins instanceof RegisterRangeInstruction) {
            RegisterRangeInstruction rr = (RegisterRangeInstruction) ins;
            return reg >= rr.getStartRegister() && reg < rr.getStartRegister() + rr.getRegisterCount();
        }
        if (ins instanceof FiveRegisterInstruction) {
            FiveRegisterInstruction f = (FiveRegisterInstruction) ins;
            int c = f.getRegisterCount();
            return (c >= 1 && f.getRegisterC() == reg) || (c >= 2 && f.getRegisterD() == reg)
                    || (c >= 3 && f.getRegisterE() == reg) || (c >= 4 && f.getRegisterF() == reg)
                    || (c >= 5 && f.getRegisterG() == reg);
        }
        if (ins instanceof ThreeRegisterInstruction) {
            ThreeRegisterInstruction t = (ThreeRegisterInstruction) ins;
            return t.getRegisterA() == reg || t.getRegisterB() == reg || t.getRegisterC() == reg;
        }
        if (ins instanceof TwoRegisterInstruction) {
            TwoRegisterInstruction t = (TwoRegisterInstruction) ins;
            return t.getRegisterA() == reg || t.getRegisterB() == reg;
        }
        if (ins instanceof OneRegisterInstruction) {
            return ((OneRegisterInstruction) ins).getRegisterA() == reg;
        }
        return false;
    }
}
