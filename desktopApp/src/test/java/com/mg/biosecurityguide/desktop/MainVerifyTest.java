package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.Library;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.nio.file.Files;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import static org.junit.Assert.*;

public class MainVerifyTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test public void nativeVerificationWritesItsIdentityWithoutOpeningTheProfile() throws Exception {
        Path report = temporary.getRoot().toPath().resolve("verification report.txt");
        Path profile = DesktopPaths.preferences();
        boolean existed = Files.exists(profile);
        Main.main(new String[]{"--verify", "--output", report.toString()});
        String text = Files.readString(report);
        Library library = Library.load();
        assertTrue(text.contains("version=" + library.bundle.version + "\n"));
        assertTrue(text.contains("commit=" + library.bundle.commit + "\n"));
        assertTrue(text.contains("preferences=" + profile + "\n"));
        assertEquals(existed, Files.exists(profile));
    }

    @Test public void verificationNeverOverwritesAnExistingReport() throws Exception {
        Path report = temporary.newFile("existing.txt").toPath();
        Files.writeString(report, "preserve this file");
        assertThrows(FileAlreadyExistsException.class,
            () -> Main.main(new String[]{"--verify", "--output", report.toString()}));
        assertEquals("preserve this file", Files.readString(report));
    }

    @Test public void malformedVerificationArgumentsFailWithoutOpeningAWindow() {
        assertThrows(IllegalArgumentException.class, () -> Main.main(new String[]{"--verify", "--output"}));
        assertThrows(IllegalArgumentException.class, () -> Main.main(new String[]{"--verify", "unexpected", "file"}));
    }
}
