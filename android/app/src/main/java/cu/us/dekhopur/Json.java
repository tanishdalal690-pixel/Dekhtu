package cu.us.dekhopur;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class Json {
    private Json() {}

    static JSONObject object(Object... entries) {
        JSONObject result = new JSONObject();
        try {
            for (int i = 0; i < entries.length; i += 2) {
                result.put((String) entries[i], entries[i + 1]);
            }
        } catch (JSONException error) {
            throw new IllegalArgumentException(error);
        }
        return result;
    }

    static JSONObject asObject(Object value) {
        return value instanceof JSONObject ? (JSONObject) value : new JSONObject();
    }

    static List<JSONObject> rows(Object value) {
        List<JSONObject> result = new ArrayList<>();
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.optJSONObject(i);
                if (row != null) result.add(row);
            }
        }
        return result;
    }

    static String str(JSONObject value, String key) {
        return value.isNull(key) ? "" : value.optString(key, "");
    }

    static String first(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) return value;
        }
        return "";
    }
}
