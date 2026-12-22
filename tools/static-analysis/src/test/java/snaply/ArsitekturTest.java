package snaply;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.library.GeneralCodingRules;
import java.nio.file.Paths;
import org.junit.BeforeClass;
import org.junit.Test;

/** Aturan arsitektur Snaply, diperiksa pada kelas debug hasil kompilasi. */
public class ArsitekturTest {

    private static final String AKAR = "com.example.gallerycleaner";
    private static JavaClasses kelas;

    @BeforeClass
    public static void muat() {
        kelas = new ClassFileImporter().importPath(Paths.get(System.getProperty("dirKelas")));
    }

    @Test
    public void temaTidakBergantungPadaKomponen() {
        noClasses().that().resideInAPackage(AKAR + ".ui.theme..")
                .should().dependOnClassesThat().resideInAPackage(AKAR + ".ui.components..")
                .check(kelas);
    }

    @Test
    public void lapisanDataTidakBergantungPadaUiCompose() {
        noClasses().that().haveNameMatching(".*\\.\\w*(Store|Repository|Scanner|Helper)(\\$.*)?")
                .should().dependOnClassesThat()
                .resideInAnyPackage("androidx.compose.ui..", "androidx.compose.material3..")
                .check(kelas);
    }

    @Test
    public void workerDiberiAkhiranWorker() {
        classes().that().areAssignableTo("androidx.work.ListenableWorker")
                .should().haveSimpleNameEndingWith("Worker")
                .check(kelas);
    }

    @Test
    public void tidakMemakaiGlobalScope() {
        noClasses().should().dependOnClassesThat()
                .haveFullyQualifiedName("kotlinx.coroutines.GlobalScope")
                .check(kelas);
    }

    @Test
    public void tidakMenulisKeStandardStream() {
        GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS.check(kelas);
    }
}
