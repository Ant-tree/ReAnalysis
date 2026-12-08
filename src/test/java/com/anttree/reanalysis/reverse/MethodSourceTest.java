package com.anttree.reanalysis.reverse;

import com.anttree.reanalysis.common.JavaSourceScanner;
import com.anttree.reanalysis.patch.DecompiledMethod;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MethodSourceTest {

    private static final String OUTER_CODE = "public class MainActivity {\n"
            + "    private void showDialog() {\n"
            + "        new AlertDialog.Builder(this).setPositiveButton(\"OK\", new DialogInterface.OnClickListener() {\n"
            + "            @Override // android.content.DialogInterface.OnClickListener\n"
            + "            public void onClick(DialogInterface dialogInterface, int i) {\n"
            + "                if (i > 0) {\n"
            + "                    log(\"} not a brace {\", '}');\n"
            + "                }\n"
            + "            }\n"
            + "        }).show();\n"
            + "    }\n"
            + "}\n";

    @Test
    void extractsMethodOfAnonymousClassFromOuterCode() {
        int position = OUTER_CODE.indexOf("public void onClick");
        String method = MethodSource.extract(OUTER_CODE, position, "onClick").orElseThrow();
        assertTrue(method.trim().startsWith("public void onClick("));
        assertTrue(method.endsWith("            }"));
        assertTrue(new JavaSourceScanner(method).isBraceBalanced());
        assertFalse(method.contains("showDialog"));
    }

    @Test
    void rejectsCodeThatCoversOuterMethodAndIsCutInTheMiddle() {
        String truncated = OUTER_CODE.substring(OUTER_CODE.indexOf("    private void showDialog"), OUTER_CODE.indexOf("                }\n"));
        assertFalse(MethodSource.isComplete(truncated, "onClick"));
        assertEquals(Optional.empty(), DecompiledMethod.parse(truncated));
    }

    @Test
    void acceptsCompleteMethodCode() {
        String method = "    @SuppressLint({\"NewApi\"})\n"
                + "    public void onClick(DialogInterface dialogInterface, int i) {\n"
                + "        run(\"{\");\n"
                + "    }\n";
        assertTrue(MethodSource.isComplete(method, "onClick"));
        assertEquals("    run(\"{\");", DecompiledMethod.parse(method).orElseThrow().body());
    }

    @Test
    void doesNotTreatCallSiteAsDeclaration() {
        String code = "class A {\n    void a() {\n        onClick(null, 0);\n    }\n}\n";
        int position = code.indexOf("onClick");
        assertEquals(Optional.empty(), MethodSource.extract(code, position, "onClick"));
    }
}
