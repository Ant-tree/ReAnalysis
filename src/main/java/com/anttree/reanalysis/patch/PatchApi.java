package com.anttree.reanalysis.patch;

import com.anttree.reanalysis.common.Messages;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 패치 소스에서 사용하는 어노테이션. 컴파일할 때 소스로 함께 넣고, 병합할 때 제거한다.
 */
public final class PatchApi {

    public static final String PACKAGE = "com.anttree.reanalysis.patch.api";
    public static final String INTERNAL_PACKAGE = PACKAGE.replace('.', '/') + "/";

    public static final String PATCH = "Patch";
    public static final String REPLACE = "Replace";
    public static final String ADD = "Add";
    public static final String SHADOW = "Shadow";
    public static final String TARGET_DEX = "TargetDex";

    private PatchApi() {
    }

    public static String descriptorOf(String annotation) {
        return "L" + INTERNAL_PACKAGE + annotation + ";";
    }

    public static boolean isApiClass(String internalName) {
        return internalName.startsWith(INTERNAL_PACKAGE);
    }

    /**
     * 어노테이션 이름과 소스 코드.
     */
    public static Map<String, String> sources() {
        Map<String, String> sources = new LinkedHashMap<>();
        sources.put(PATCH, annotation(
                PATCH,
                "ElementType.TYPE",
                "    /** " + Messages.get("patchapi.patch.value") + " */\n"
                        + "    String value();\n"
        ));
        sources.put(REPLACE, annotation(REPLACE, "ElementType.METHOD, ElementType.FIELD", ""));
        sources.put(ADD, annotation(ADD, "ElementType.METHOD, ElementType.FIELD", ""));
        sources.put(SHADOW, annotation(SHADOW, "ElementType.METHOD, ElementType.FIELD", ""));
        sources.put(TARGET_DEX, annotation(
                TARGET_DEX,
                "ElementType.TYPE",
                "    /** " + Messages.get("patchapi.targetdex.value") + " */\n"
                        + "    String value();\n"
        ));
        return sources;
    }

    private static String annotation(String name, String targets, String body) {
        return "package " + PACKAGE + ";\n\n"
                + "import java.lang.annotation.ElementType;\n"
                + "import java.lang.annotation.Retention;\n"
                + "import java.lang.annotation.RetentionPolicy;\n"
                + "import java.lang.annotation.Target;\n\n"
                + "@Retention(RetentionPolicy.CLASS)\n"
                + "@Target({" + targets + "})\n"
                + "public @interface " + name + " {\n"
                + body
                + "}\n";
    }
}
