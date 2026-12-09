package ca.litten.ios_obscura_server;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.util.HashMap;
import java.util.Map;

public class Removals {
    public static class RemovalData {
        public final int httpCode;
        public final String errorText;
        public final String shortErr;
        public RemovalData(int httpCode, String errorText, String shortErr) {
            this.httpCode = httpCode;
            this.errorText = errorText;
            this.shortErr = shortErr;
        }
    }

    private static Map<String, RemovalData> lookupData;
    private static Map<String, String> appRemovals;

    public static boolean appIsRemoved(String bundleID) {
        return appRemovals.containsKey(bundleID);
    }

    public static RemovalData removalDataForApp(String bundleID) {
        if (!appIsRemoved(bundleID)) return null;
        return lookupData.get(appRemovals.get(bundleID));
    }

    public static void reloadRemovals(File file) {
        JSONObject object;
        try {
            FileReader reader = new FileReader(file);
            StringBuilder out = new StringBuilder();
            char[] buf = new char[4096];
            int read;
            while (reader.ready()) {
                read = reader.read(buf);
                for (int i = 0; i < read; i++)
                    out.append(buf[i]);
            }
            object = new JSONObject(out.toString());
        } catch (Exception e) {
            e.printStackTrace();
            return;
        }
        HashMap<String, String> removals = new HashMap<>();
        object.getJSONObject("removals").keys().forEachRemaining(app ->
                removals.put(app, object.getJSONObject("removals").getString(app)));
        HashMap<String, RemovalData> lookups = new HashMap<>();
        object.getJSONObject("removalReasons").keys().forEachRemaining(reason -> {
            JSONObject removalData = object.getJSONObject("removalReasons").getJSONObject(reason);
            lookups.put(reason, new RemovalData(removalData.getInt("err"),
                    removalData.getString("str"),
                    removalData.getString("she")));
        });
        lookupData = lookups;
        appRemovals = removals;
    }
}
