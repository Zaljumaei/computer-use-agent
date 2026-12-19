package org.example;

import org.example.tools.ComputerTools.Click;
import org.example.tools.files.FileTools.WriteFile;
import org.junit.Test;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class StepLogTest {
    @Test public void showsNumberedEnglishStepsAndHidesFileContents() {
        var lines = new ArrayList<String>();
        var log = new StepLog(lines::add);
        log.action(new Click(5, 6), "Search\nbutton", "");
        log.action(new WriteFile("train.txt", "secret"), "", "Verified on disk: secret");
        assertEquals("01  click       Search button", lines.getFirst());
        assertTrue(lines.get(1).startsWith("02  write"));
        assertTrue(lines.get(2).startsWith("03  verify"));
        assertFalse(lines.toString().contains("secret"));
    }
}
