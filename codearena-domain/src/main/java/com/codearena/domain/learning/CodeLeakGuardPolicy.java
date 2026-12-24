package com.codearena.domain.learning;

import java.util.regex.Pattern;

public class CodeLeakGuardPolicy {

    private static final int FULL_OUTLINE_LEVEL = 4;
    private static final String REDACTION_NOTICE =
            "[Code snippet withheld at hint levels 1-3 to encourage independent solving.]";
    private static final Pattern FENCED_CODE_BLOCK =
            Pattern.compile("```[\\s\\S]*?```", Pattern.MULTILINE);
    private static final Pattern UNCLOSED_FENCE = Pattern.compile("```[\\s\\S]*$");
    private static final Pattern JAVA_BOILERPLATE =
            Pattern.compile(
                    "(?im)^.*((public\\s+)?class\\s+Solution\\b"
                            + "|public\\s+static\\s+void\\s+main|import\\s+java\\.).*$");

    public String sanitize(String guidanceText, int hintLevel) {
        if (guidanceText == null || guidanceText.isBlank()) {
            return "";
        }
        if (hintLevel >= FULL_OUTLINE_LEVEL) {
            return guidanceText;
        }
        String withoutFences = FENCED_CODE_BLOCK.matcher(guidanceText).replaceAll(REDACTION_NOTICE);
        String withoutUnclosed = UNCLOSED_FENCE.matcher(withoutFences).replaceAll(REDACTION_NOTICE);
        return JAVA_BOILERPLATE.matcher(withoutUnclosed).replaceAll(REDACTION_NOTICE);
    }

    public boolean containsBlockedCode(String guidanceText, int hintLevel) {
        if (hintLevel >= FULL_OUTLINE_LEVEL || guidanceText == null) {
            return false;
        }
        return FENCED_CODE_BLOCK.matcher(guidanceText).find()
                || UNCLOSED_FENCE.matcher(guidanceText).find()
                || JAVA_BOILERPLATE.matcher(guidanceText).find();
    }
}
