package com.freddyold.fstaffcore.analyzer;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ordered set of check-name -> value pairs for one analyzer run, plus the
 * target's name for display. LinkedHashMap keeps the 6 checks in a
 * consistent, predictable order when rendered in chat or a GUI.
 */
public class AnalyzerResult {

    private final String targetName;
    private final Map<String, String> checks = new LinkedHashMap<>();

    public AnalyzerResult(String targetName) {
        this.targetName = targetName;
    }

    public void put(String checkName, String value) {
        checks.put(checkName, value);
    }

    public String getTargetName() {
        return targetName;
    }

    public Map<String, String> getChecks() {
        return checks;
    }
}
