package com.purchasevault.app.models;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight pre-return / warranty claim checklist item stored as JSON in Room.
 */
public class ChecklistItem {

    private final String label;
    private boolean checked;

    public ChecklistItem(@NonNull String label, boolean checked) {
        this.label = label;
        this.checked = checked;
    }

    @NonNull
    public String getLabel() {
        return label;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }

    @NonNull
    public static String toJson(@Nullable List<ChecklistItem> items) {
        if (items == null || items.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (ChecklistItem item : items) {
            if (item == null || item.getLabel().trim().isEmpty()) {
                continue;
            }
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append("{\"label\":\"").append(escapeJson(item.getLabel().trim()))
                    .append("\",\"checked\":").append(item.isChecked()).append('}');
        }
        if (first) {
            return "";
        }
        sb.append(']');
        return sb.toString();
    }

    @NonNull
    public static List<ChecklistItem> fromJson(@Nullable String json) {
        List<ChecklistItem> result = new ArrayList<>();
        if (json == null) {
            return result;
        }
        String trimmed = json.trim();
        if (trimmed.isEmpty() || !trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return result;
        }
        int i = 1;
        int len = trimmed.length() - 1;
        while (i < len) {
            int objStart = trimmed.indexOf('{', i);
            if (objStart < 0 || objStart >= len) {
                break;
            }
            String label = null;
            boolean isChecked = false;
            int pos = objStart + 1;
            boolean inString = false;
            boolean escaped = false;
            int objEnd = -1;
            for (int k = pos; k < len; k++) {
                char c = trimmed.charAt(k);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\' && inString) {
                    escaped = true;
                } else if (c == '"') {
                    inString = !inString;
                } else if (c == '}' && !inString) {
                    objEnd = k;
                    break;
                }
            }
            if (objEnd < 0) {
                break;
            }
            String objBody = trimmed.substring(objStart + 1, objEnd);
            label = extractStringField(objBody, "label");
            isChecked = extractBooleanField(objBody, "checked");
            if (label != null && !label.trim().isEmpty()) {
                result.add(new ChecklistItem(label.trim(), isChecked));
            }
            i = objEnd + 1;
        }
        return result;
    }

    private static String escapeJson(@NonNull String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\':
                    out.append("\\\\");
                    break;
                case '"':
                    out.append("\\\"");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    out.append(c);
                    break;
            }
        }
        return out.toString();
    }

    @Nullable
    private static String extractStringField(@NonNull String body, @NonNull String key) {
        String token = "\"" + key + "\"";
        int keyIdx = body.indexOf(token);
        if (keyIdx < 0) {
            return null;
        }
        int colon = body.indexOf(':', keyIdx + token.length());
        if (colon < 0) {
            return null;
        }
        int quoteStart = body.indexOf('"', colon + 1);
        if (quoteStart < 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        boolean escaped = false;
        for (int i = quoteStart + 1; i < body.length(); i++) {
            char c = body.charAt(i);
            if (escaped) {
                switch (c) {
                    case 'n':
                        sb.append('\n');
                        break;
                    case 'r':
                        sb.append('\r');
                        break;
                    case 't':
                        sb.append('\t');
                        break;
                    default:
                        sb.append(c);
                        break;
                }
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
            }
        }
        return null;
    }

    private static boolean extractBooleanField(@NonNull String body, @NonNull String key) {
        String token = "\"" + key + "\"";
        int keyIdx = body.indexOf(token);
        if (keyIdx < 0) {
            return false;
        }
        int colon = body.indexOf(':', keyIdx + token.length());
        if (colon < 0) {
            return false;
        }
        String rest = body.substring(colon + 1).trim();
        return rest.startsWith("true");
    }
}
