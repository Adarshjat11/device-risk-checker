package com.bugsmirror.riskchecker;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RiskCheckerUnitTest {

    @Test
    public void testScore_noFindings_is100() {
        assertEquals(100, RiskChecker.calculateScore(Collections.emptyList()));
    }

    @Test
    public void testScore_mixedSeverities() {
        List<Finding> findings = Arrays.asList(
                new Finding("ACCESSIBILITY_APPS", "HIGH", "Accessibility", "AppA"),
                new Finding("USB_DEBUGGING_ON", "MEDIUM", "USB Debugging", "Enabled"),
                new Finding("ROOT_DETECTED", "LOW", "Root", "su found")
        );
        // 100 - 30 - 15 - 5 = 50
        assertEquals(50, RiskChecker.calculateScore(findings));
    }

    @Test
    public void testScore_clampedAtZero() {
        List<Finding> findings = Arrays.asList(
                new Finding("H1", "HIGH", "H1", ""),
                new Finding("H2", "HIGH", "H2", ""),
                new Finding("H3", "HIGH", "H3", ""),
                new Finding("H4", "HIGH", "H4", "")
        );
        assertEquals(0, RiskChecker.calculateScore(findings));
    }
}