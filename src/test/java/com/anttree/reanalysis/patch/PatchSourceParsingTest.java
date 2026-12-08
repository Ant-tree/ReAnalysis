package com.anttree.reanalysis.patch;

import com.anttree.reanalysis.convert.DefaultPackage;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatchSourceParsingTest {

    @Test
    void readsPatchTargetFromAnnotation() {
        PatchSource source = new PatchSource("a.B_Patch", "@Patch(\"com.example.Outer$Inner\")\nclass B_Patch {}", true);
        assertEquals(Optional.of("com/example/Outer$Inner"), source.patchTarget());
    }

    @Test
    void readsPatchTargetWithValueKeyAndDefaultPackage() {
        PatchSource source = new PatchSource("defpackage.j3_Patch", "@Patch( value = \"defpackage.j3\" )", true);
        assertEquals(Optional.of("j3"), source.patchTarget());
    }

    @Test
    void standaloneClassHasNoTarget() {
        assertTrue(new PatchSource("a.Added", "public class Added {}", true).patchTarget().isEmpty());
    }

    @Test
    void relocatesOnlyDefaultPackageClasses() {
        assertEquals("defpackage/j3", DefaultPackage.relocate("j3"));
        assertEquals("com/a/B", DefaultPackage.relocate("com/a/B"));
        assertEquals("j3", DefaultPackage.restore("defpackage/j3"));
        assertEquals("defpackage/sub/C", DefaultPackage.restore("defpackage/sub/C"));
    }

    @Test
    void splitsDecompiledMethodIntoDeclarationAndBody() {
        String code = "    /* JADX WARN: comment */\n"
                + "    @Override // android.app.Activity\n"
                + "    @SuppressLint({\"NewApi\"})\n"
                + "    protected void onCreate(Bundle bundle) {\n"
                + "        super.onCreate(bundle);\n"
                + "        if (bundle != null) {\n"
                + "            run();\n"
                + "        }\n"
                + "    }\n";
        DecompiledMethod method = DecompiledMethod.parse(code).orElseThrow();
        assertEquals("protected void onCreate(Bundle bundle)", method.declaration());
        assertEquals("    super.onCreate(bundle);\n    if (bundle != null) {\n        run();\n    }", method.body());
    }

    @Test
    void removesModifiersThatCannotHaveBody() {
        DecompiledMethod method = DecompiledMethod.parse("public abstract native int size() {\n    return 0;\n}").orElseThrow();
        assertEquals("public int size()", method.declaration());
    }

    @Test
    void removesThrowableFromNestedMethodDeclarations() {
        String body = "    new Thread(new Runnable() {\n"
                + "        public void run() throws Throwable {\n"
                + "            work();\n"
                + "        }\n"
                + "    });\n"
                + "    listener = new OnClickListener() {\n"
                + "        public void onClick(DialogInterface d, int i) throws java.lang.Throwable {\n"
                + "        }\n"
                + "    };";
        String cleaned = PatchTemplateGenerator.withoutNestedThrowable(body);
        assertTrue(!cleaned.contains("Throwable"));
        assertTrue(cleaned.contains("public void run() {"));
        assertTrue(cleaned.contains("public void onClick(DialogInterface d, int i) {"));
    }

    @Test
    void namesNestedTypesOnlyWhenOuterClassExists() {
        JavaTypeNames names = new JavaTypeNames(name -> name.equals("com/a/Outer") || name.equals("j3"));
        assertEquals("com.a.Outer.Inner", names.sourceName("com/a/Outer$Inner"));
        assertEquals("com.a.Not$Nested", names.sourceName("com/a/Not$Nested"));
        assertEquals("defpackage.j3.a", names.sourceName("j3$a"));
        assertTrue(!names.isReferable(org.objectweb.asm.Type.getObjectType("com/a/Outer$1")));
    }
}
