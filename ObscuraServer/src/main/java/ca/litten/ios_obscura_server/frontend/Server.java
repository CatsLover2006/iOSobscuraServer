package ca.litten.ios_obscura_server.frontend;

import ca.litten.ios_obscura_server.Main;
import ca.litten.ios_obscura_server.Removals;
import ca.litten.ios_obscura_server.backend.App;
import ca.litten.ios_obscura_server.backend.AppList;
import ca.litten.ios_obscura_server.parser.CPUarch;
import com.dd.plist.NSArray;
import com.dd.plist.NSDictionary;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.spi.HttpServerProvider;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class Server {
    private final HttpServer server;
    private static final HttpServerProvider provider = HttpServerProvider.provider();
    private static final Random rand = new Random();
    private static final byte[] searchIcon;
    private static final byte[] searchIcon7;
    private static final byte[] favicon;
    private static final byte[] mainicon;
    private static final byte[] icon32;
    private static final byte[] icon16;
    private static final byte[] iconMask7;
    private static long lastReload = 0;
    public static boolean allowReload = false;
    private static String serverName = "localhost";
    private static String donateURL = "";
    private static String repeaterPrefix = "";
    private static String headerTag = "";
    private static boolean recentUrlUpdate = false;
    private static int port;
    private static ErrorPageCreator errorPages;
    private static final LinkedList<String> featuredApps = new LinkedList<>();
    private final ThreadPoolExecutor serverExecutor;
    
    static {
        try {
            File file = new File("searchIcon.jpg");
            FileInputStream search = new FileInputStream(file);
            searchIcon = new byte[Math.toIntExact(file.length())];
            search.read(searchIcon);
            search.close();
            file = new File("searchIcon7.jpg");
            FileInputStream search7 = new FileInputStream(file);
            searchIcon7 = new byte[Math.toIntExact(file.length())];
            search7.read(searchIcon7);
            search7.close();
            file = new File("iconMask7.svg");
            FileInputStream mask7 = new FileInputStream(file);
            iconMask7 = new byte[Math.toIntExact(file.length())];
            mask7.read(iconMask7);
            mask7.close();
            file = new File("favicon.ico");
            FileInputStream fav = new FileInputStream(file);
            favicon = new byte[Math.toIntExact(file.length())];
            fav.read(favicon);
            fav.close();
            file = new File("icon.png");
            FileInputStream icon = new FileInputStream(file);
            mainicon = new byte[Math.toIntExact(file.length())];
            icon.read(mainicon);
            icon.close();
            file = new File("icon16.png");
            FileInputStream icon16f = new FileInputStream(file);
            icon16 = new byte[Math.toIntExact(file.length())];
            icon16f.read(icon16);
            icon16f.close();
            file = new File("icon32.png");
            FileInputStream icon32f = new FileInputStream(file);
            icon32 = new byte[Math.toIntExact(file.length())];
            icon32f.read(icon32);
            icon32f.close();
            file = new File("config.json");
            FileReader reader = new FileReader(file);
            StringBuilder out = new StringBuilder();
            char[] buf = new char[4096];
            int read;
            while (reader.ready()) {
                read = reader.read(buf);
                for (int i = 0; i < read; i++)
                    out.append(buf[i]);
            }
            JSONObject object = new JSONObject(out.toString());
            serverName = object.getString("host");
            donateURL = object.getString("donate_url");
            headerTag = object.getString("header_tags");
            repeaterPrefix = object.getString("repeater_url_prefix");
            try {
                recentUrlUpdate = object.getBoolean("recent_url_change");
            } catch (Exception e) {
                recentUrlUpdate = false;
            }
            errorPages = new ErrorPageCreator(headerTag);
            port = object.getInt("port");
            try {
                for (Object o : object.getJSONArray("featured")) {
                    featuredApps.addLast(o.toString());
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static final AtomicBoolean isReloading = new AtomicBoolean(false);

    private static long lastRemovalsReloadTime;

    private static final String iOS7mask = "-webkit-mask-image:url(\"/getIconMask7\");-webkit-mask-size:cover;mask-image:url(\"/getIconMask7\");mask-size:cover;";

    public Server() throws IOException {
        lastReload = System.currentTimeMillis();
        lastRemovalsReloadTime = System.currentTimeMillis();
        server = provider.createHttpServer(new InetSocketAddress(port), -1);
        serverExecutor = new ThreadPoolExecutor(Runtime.getRuntime().availableProcessors() * 4,
                Runtime.getRuntime().availableProcessors() * 1024,
                120, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        server.setExecutor(serverExecutor);
        server.createContext("/").setHandler(exchange -> {
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            String exchangeURI = exchange.getRequestURI().toString();
            if (!(exchangeURI.equals("/") || exchangeURI.isEmpty() || exchangeURI.toLowerCase().equals("/debug")
                    || exchangeURI.toLowerCase().equals("/debug/"))) {
                byte[] bytes = errorPages.general404.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            boolean debugMode = exchangeURI.toLowerCase().contains("debug");
            StringBuilder out = new StringBuilder();
            out.append(Templates.generateBasicHeader("Legacy iOS App Finder", headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div><center><strong>Legacy iOS App Finder Homepage</strong></center></div></div>");
            if (debugMode) out.append("<div><div>Debug Mode</div></div>");
            out.append("<div><div><form action=\"");
            if (debugMode) out.append("/debug");
            out.append("/searchPost\"><input type\"text\" name=\"search\" value=\"\" style=\"-webkit-appearance:none;border-bottom:1px solid #999\" placeholder=\"Search\"><button style=\"float:right;background:none\" type=\"submit\"><img class=\"search\" src=\"/searchIcon\"></button></form></div></div></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchangeURI)
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            App app;
            if (!featuredApps.isEmpty()) {
                out.append("<label>Featured Apps</label><fieldset class=\"iconList\">");
                boolean foundApps = false;
                for (String bundleID : featuredApps) {
                    app = AppList.getAppByBundleID(bundleID);
                    if (app == null || !app.showAppForVersion(iOS_ver)) continue;
                    foundApps = true;
                    if (debugMode)
                        out.append("<a href=\"/debug/getAppVersions/").append(app.getBundleID())
                                .append("\"><div><div><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                                .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                                .append(app.getBundleID()).append("'\"><center style=\"line-height: 11px\"><br>").append(cutStringTo(app.getName(), 15))
                                .append("<br><small style=\"font-size:x-small\">").append(app.getBundleID()).append("<br>URL Count: ").append(app.getAllUrls().size()).append("</small></center></div></div></a>");
                    else
                        out.append("<a href=\"getAppVersions/").append(app.getBundleID())
                                .append("\"><div><div><img loading=\"lazy\" class=\"appIcon\" src=\"getAppIcon/")
                                .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                                .append(app.getBundleID()).append("'\"><center>")
                                .append(cutStringTo(app.getName(), 15)).append("</center></div></div></a>");
                }
                if (!foundApps) out.append("<div><div>No featured apps support your iOS version.</div></div>");
                out.append("</fieldset>");
            }
            out.append("<label>Some Apps</label><fieldset class=\"iconList\">");
            List<App> apps = AppList.listAppsThatSupportVersion(iOS_ver);
            int random;
            int s = apps.size();
            if (s == 0) {
                out.append("<div><div>No apps could be found.</div></div>");
            } else for (int i = 0; i < Math.min(20, s); i++) {
                random = rand.nextInt(apps.size());
                app = apps.remove(random);
                if (debugMode)
                    out.append("<a href=\"/debug/getAppVersions/").append(app.getBundleID())
                            .append("\"><div><div><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                            .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                            .append(app.getBundleID()).append("'\"><center style=\"line-height: 11px\"><br>").append(cutStringTo(app.getName(), 15))
                            .append("<br><small style=\"font-size:x-small\">").append(app.getBundleID()).append("<br>URL Count: ").append(app.getAllUrls().size()).append("</small></center></div></div></a>");
                else
                    out.append("<a href=\"getAppVersions/").append(app.getBundleID())
                            .append("\"><div><div><img loading=\"lazy\" class=\"appIcon\" src=\"getAppIcon/")
                            .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                            .append(app.getBundleID()).append("'\"><center>")
                            .append(cutStringTo(app.getName(), 15)).append("</center></div></div></a>");
            }
            out.append("</fieldset><fieldset><a href=\"https://github.com/CatsLover2006/iOSobscuraServer\"><div><div>Check out the Github</div></div></a><a href=\"/stats\"><div><div>Server Stats</div></div></a><a href=\"/legal\"><div><div>Legal &amp; DMCA</div></div></a>");
            if (!donateURL.isEmpty())
                out.append("<a href=\"").append(donateURL).append("\"><div><div>Donate to this instance</div></div></a>");
            out.append("</fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/getCSS").setHandler(exchange -> {
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            boolean macOS_connection = userAgent.contains("Macintosh");
            StringBuilder out = new StringBuilder();
            String styleVariant = "3163da6b7950852a03d31ea77735f4e1d2ba6699";
            String radius = "border-radius:15.625%;-webkit-border-radius:8.90625px";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String ver = "";
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0"))
                    end_index--;
                for (int index = 0; index <= end_index; index++)
                    ver = ver + iOS_ver_split[index] + ".";
                ver = ver.substring(0, ver.length() - 1);
                if (App.isVersionLater("7.0", ver)) {
                    styleVariant = "c1ff8b8b33e0b3de6657c943de001d1aff84d634";
                    radius = iOS7mask;
                }
            }
            if (macOS_connection) {
                String[] split1 = userAgent.split("AppleWebKit");
                String[] split2 = split1[0].split("\\)")[0].split(" ");
                String ver = "";
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                for (int index = 0; index <= end_index; index++)
                    ver = ver + iOS_ver_split[index] + ".";
                ver = ver.substring(0, ver.length() - 1);
                if (App.isVersionLater("10.10", ver)) {
                    styleVariant = "c1ff8b8b33e0b3de6657c943de001d1aff84d634";
                    radius = iOS7mask;
                }
            }
            out.append("@import url(\"https://cydia.saurik.com/cytyle/style-")
                    .append(styleVariant).append(".css\");@import url(\"http://cydia.saurik.com/cytyle/style-")
                    .append(styleVariant).append(".css\");.appIcon{float:left;height:57px;width:57px;").append(radius).append("}body{max-width:320px}.search{height:18px;border-radius:50%;-webkit-border-radius:9px}.iconList a{height:77px}.iconList a div div{height:77px;overflow:hidden}.iconList a div div center{line-height:57px}");
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            outgoingHeaders.set("Content-Type", "text/css; charset=utf-8");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/getHeader").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            out.append("<!DOCTYPE html>\n<html><body><ol>");
            for (String key : incomingHeaders.keySet()) {
                out.append("<li>").append(key).append("<ol>");
                for (String val : incomingHeaders.get(key)) {
                    out.append("<li>").append(val).append("</li>");
                }
                out.append("</ol></li>");
            }
            out.append("</ol></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/getProxiedAppIcon/").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            App app = AppList.getAppByBundleID(splitURI[2]);
            outgoingHeaders.set("Cache-Control", "max-age=1800,immutable");
            if (app == null || app.getArtworkURL().isEmpty() || Removals.appIsRemoved(splitURI[2])) {
                // Continue
            } else if (app.getArtworkURL().startsWith("data")) {
                outgoingHeaders.set("Location", "/getAppIcon/" + splitURI[2]);
                exchange.sendResponseHeaders(308, 0);
                exchange.close();
                return;
            } else if (app.getArtworkURL().startsWith("http")) {
                URL url = new URL(app.getArtworkURL());
                URL tURL = url;
                boolean found = false;
                HttpURLConnection connection;
                {
                    boolean keepGoing = true;
                    int redirects = 0;
                    while (keepGoing) {
                        connection = (HttpURLConnection) tURL.openConnection();
                        connection.setInstanceFollowRedirects(false);
                        connection.setRequestMethod("HEAD");
                        connection.connect();
                        switch (connection.getResponseCode() / 100) {
                            case 2: { // Success
                                found = connection.getResponseCode() != 204;
                                keepGoing = false;
                                break;
                            }
                            case 3: { // Redirect
                                String location = connection.getHeaderField("Location");
                                tURL = new URL(tURL, location);
                                redirects++;
                                if (redirects > 10) {
                                    keepGoing = false;
                                }
                                break;
                            }
                            case 4:    // Client error (mostly for 404s)
                            case 5:    // Server error
                            default: { // Catchall for other errors
                                keepGoing = false;
                                break;
                            }
                        }
                        connection.disconnect();
                    }
                }
                if (found) {
                    connection = (HttpURLConnection) tURL.openConnection();
                    connection.setRequestMethod("GET");
                    connection.connect();
                    outgoingHeaders.set("Content-Type", connection.getHeaderField("Content-Type"));
                    exchange.sendResponseHeaders(200, connection.getContentLength());
                    InputStream stream = connection.getInputStream();
                    try {
                        int read = 0;
                        byte[] chunk = new byte[1024 * 4];
                        while ((read = stream.read(chunk)) != -1) {
                            exchange.getResponseBody().write(chunk, 0, read);
                        }
                    } catch (IOException e) {
                        // Error
                    }
                    exchange.close();
                    return;
                }
            }
            outgoingHeaders.set("Location", "/icon");
            exchange.sendResponseHeaders(308, 0);
            exchange.close();
        });
        server.createContext("/getAppIcon/").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            App app = AppList.getAppByBundleID(splitURI[2]);
            outgoingHeaders.set("Cache-Control", "max-age=1800,immutable");
            if (app == null || app.getArtworkURL().isEmpty() || Removals.appIsRemoved(splitURI[2])) {
                outgoingHeaders.set("Location", "/icon");
            } else if (app.getArtworkURL().startsWith("data")) {
                String[] relevantData = app.getArtworkURL().split(";");
                outgoingHeaders.set("Content-Type", relevantData[0].split(":")[1]);
                if (relevantData[0].split(":")[1].contains("svg"))
                    outgoingHeaders.set("Cache-Control", "no-cache");
                byte[] data = Base64.getDecoder().decode(relevantData[1].split(",")[1]);
                exchange.sendResponseHeaders(200, data.length);
                if (exchange.getRequestMethod() != "HEAD") exchange.getResponseBody().write(data);
                exchange.close();
                return;
            } else if (app.getArtworkURL().startsWith("http")) {
                outgoingHeaders.set("Location", app.getArtworkURL());
            }
            exchange.sendResponseHeaders(308, 0);
            exchange.close();
        });
        server.createContext("/dmca").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            outgoingHeaders.set("Location", "/legal");
            exchange.sendResponseHeaders(308, 0);
            exchange.close();
        });
        server.createContext("/legal").setHandler(exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "max-age=1800,immutable");
            byte[] bytes = errorPages.legalPage.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/trollapps").setHandler(exchange -> {
            JSONObject root = new JSONObject();
            String now = ZonedDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ISO_INSTANT);
            root.put("name", "iOS App Index");
            root.put("website", "https://" + serverName);
            root.put("iconURL", "https://" + serverName + "/icon");
            JSONObject empty = new JSONObject();
            JSONArray appsList = new JSONArray(AppList.searchApps("").parallelStream().map(app -> {
                    if (app.getAllUrls().isEmpty()) return null;
                    JSONObject appJSON = new JSONObject();
                    appJSON.put("name", app.getName());
                    appJSON.put("bundleIdentifier", app.getBundleID());
                    appJSON.put("developerName", app.getDeveloper());
                    appJSON.put("localizedDescription", "The app with bundle ID: " + app.getBundleID());
                    appJSON.put("iconURL", "https://" + serverName + "/getAppIcon/" + app.getBundleID());
                    appJSON.put("appPermissions", empty);
                    ArrayList<JSONObject> reverseArr = new ArrayList<>();
                    for (String version : app.getSupportedAppVersions("999999999")) {
                        App.VersionLink[] versions = app.getLinksForVersion(version);
                        for (int i = 0; i < versions.length; i++) {
                            boolean skip = true;
                            for (CPUarch arch : CPUarch.values()) {
                                if (versions[i].getBinary().supportsArchitecture(arch)) {
                                    if (!versions[i].getBinary().architectureEncrypted(arch)) {
                                        skip = false;
                                        break;
                                    }
                                }
                            }
                            if (skip) continue;
                            JSONObject versionObject = new JSONObject();
                            versionObject.put("version", version);
                            versionObject.put("buildVersion", versions[i].getBuildVersion());
                            versionObject.put("marketingVersion", version + " (" + versions[i].getBuildVersion() + ") #" + i);
                            String url = versions[i].getUrl();
                            StringBuilder description = new StringBuilder();
                            description.append("#").append(i + 1).append(", ").append(versions[i].getUrl().split("//")[1].split("/")[0]);
                            if (url.split("//")[1].split("/")[0].contains("archive.org"))
                                description.append(", ").append(versions[i].getUrl().split("//")[1].split("/")[2]);
                            if (url.startsWith("https"))
                                description.append(", SSL");
                            versionObject.put("downloadURL", url);
                            versionObject.put("date", now);
                            versionObject.put("localizedDescription", description.toString());
                            versionObject.put("minOSVersion", app.getCompatibleVersion(version));
                            if (!versions[i].getBinary().supportsArchitecture(CPUarch.ARM64) &&
                                    !versions[i].getBinary().supportsArchitecture(CPUarch.ARM64v8) &&
                                    !versions[i].getBinary().supportsArchitecture(CPUarch.ARM64e) &&
                                    !versions[i].getBinary().supportsArchitecture(CPUarch.ARM64e_legacy)) {
                                versionObject.put("maxOSVersion", "10.99.99");
                            }
                            versionObject.put("size", versions[i].getSize());
                            reverseArr.add(0, versionObject);
                        }
                    }
                    if (reverseArr.isEmpty()) return null;
                    JSONArray versionArr = new JSONArray(reverseArr);
                    appJSON.put("versions", versionArr);
                    return appJSON;
                }).filter(json -> json != null).collect(Collectors.toList()));
            root.put("apps", appsList);
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "application/json");
            outgoingHeaders.set("Cache-Control", "max-age=1800,immutable");
            byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/debug/getAppVersions/").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            if (Removals.appIsRemoved(splitURI[3])) {
                Removals.RemovalData removal = Removals.removalDataForApp(splitURI[3]);
                byte[] bytes;
                if (removal == null) bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                else bytes = errorPages.removalBytes(headerTag, removal);
                exchange.sendResponseHeaders(removal == null ? 404 : removal.httpCode, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            App app = AppList.getAppByBundleID(splitURI[3]);
            if (app == null) {
                byte[] bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            out.append(Templates.generateBasicHeader(app.getName(), headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div style=\"height:57px;overflow:hidden\"><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                    .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                    .append(app.getBundleID()).append("'\"><strong style=\"padding:.5em 0;line-height:57px\"><center>").append(cutStringTo(app.getName(), 20))
                    .append("</center></strong></div></div><div><div>").append(app.getDeveloper())
                    .append("</div></div><div><div>Debug Mode</div></div><a href=\"javascript:history.back()\"><div><div>Go Back</div></div></a></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchange.getRequestURI().toString())
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            out.append("<label>Versions</label><fieldset>");
            String[] versions = app.getSupportedAppVersions(iOS_ver);
            if (versions.length == 0) {
                out.append("<div><div>No Known Versions</div></div>");
            } else for (String version : versions) {
                out.append("<a href=\"/debug/getAppVersionLinks/").append(app.getBundleID()).append("/").append(version)
                        .append("\"><div><div>").append(version).append(" <small style=\"font-size:x-small\">URLs: ")
                        .append(app.getLinksForVersion(version).length).append("</small></div></div></a>");
            }
            out.append("</fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/getAppVersions/").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            if (!featuredApps.contains(splitURI[2])) {
                outgoingHeaders.set("X-Robots-Tag", "noindex");
            }
            if (Removals.appIsRemoved(splitURI[2])) {
                Removals.RemovalData removal = Removals.removalDataForApp(splitURI[2]);
                byte[] bytes;
                if (removal == null) bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                else bytes = errorPages.removalBytes(headerTag, removal);
                exchange.sendResponseHeaders(removal == null ? 404 : removal.httpCode, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            App app = AppList.getAppByBundleID(splitURI[2]);
            if (app == null) {
                byte[] bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            out.append(Templates.generateBasicHeader(app.getName(), headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div style=\"height:57px;overflow:hidden\"><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                    .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                    .append(app.getBundleID()).append("'\"><strong style=\"padding:.5em 0;line-height:57px\"><center>").append(cutStringTo(app.getName(), 20))
                    .append("</center></strong></div></div><div><div>").append(app.getDeveloper())
                    .append("</div></div><a href=\"javascript:history.back()\"><div><div>Go Back</div></div></a></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchange.getRequestURI().toString())
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            out.append("<label>Versions</label><fieldset>");
            String[] versions = app.getSupportedAppVersions(iOS_ver);
            if (versions.length == 0) {
                out.append("<div><div>No Known Versions</div></div>");
            } else for (String version : versions) {
                out.append("<a href=\"/getAppVersionLinks/").append(app.getBundleID()).append("/").append(version)
                        .append("\"><div><div>").append(version).append("</div></div></a>");
            }
            out.append("</fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/generateInstallManifest/").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            App app = AppList.getAppByBundleID(splitURI[2]);
            if (app == null) {
                outgoingHeaders.set("Content-Type", "text/html");
                exchange.sendResponseHeaders(404, errorPages.app404.length());
                exchange.getResponseBody().write(errorPages.app404.getBytes(StandardCharsets.UTF_8));
                exchange.close();
                return;
            }
            outgoingHeaders.set("Content-Type", "text/xml");
            App.VersionLink[] versions = app.getLinksForVersion(splitURI[3]);
            NSDictionary root = new NSDictionary();
            NSDictionary item = new NSDictionary();
            NSDictionary[] asset = new NSDictionary[2];
            NSDictionary metadata = new NSDictionary();
            asset[0] = new NSDictionary();
            asset[0].put("kind", "software-package");
            asset[0].put("url", versions[Integer.parseInt(splitURI[4])].getUrl());
            asset[1] = new NSDictionary();
            asset[1].put("kind", "display-image");
            asset[1].put("needs-shine", false);
            asset[1].put("url", "https://" + serverName + "/getAppIcon/" + app.getBundleID());
            metadata.put("bundle-identifier", versions[Integer.parseInt(splitURI[4])].getTrueBundleID());
            metadata.put("bundle-version", splitURI[3]);
            metadata.put("kind", "software");
            metadata.put("title", app.getName());
            item.put("assets", new NSArray(asset));
            item.put("metadata", metadata);
            root.put("items", new NSArray(new NSDictionary[] {item}));
            byte[] bytes = root.toXMLPropertyList().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/generateProxiedInstallManifest/").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            App app = AppList.getAppByBundleID(splitURI[2]);
            if (app == null) {
                outgoingHeaders.set("Content-Type", "text/html");
                exchange.sendResponseHeaders(404, errorPages.app404.length());
                exchange.getResponseBody().write(errorPages.app404.getBytes(StandardCharsets.UTF_8));
                exchange.close();
                return;
            }
            outgoingHeaders.set("Content-Type", "text/xml");
            App.VersionLink[] versions = app.getLinksForVersion(splitURI[3]);
            NSDictionary root = new NSDictionary();
            NSDictionary item = new NSDictionary();
            NSDictionary[] asset = new NSDictionary[2];
            NSDictionary metadata = new NSDictionary();
            asset[0] = new NSDictionary();
            asset[0].put("kind", "software-package");
            asset[0].put("url", repeaterPrefix + versions[Integer.parseInt(splitURI[4])].getUrl());
            asset[1] = new NSDictionary();
            asset[1].put("kind", "display-image");
            asset[1].put("needs-shine", false);
            asset[1].put("url", repeaterPrefix + "https://" + serverName + "/getAppIcon/" + app.getBundleID());
            metadata.put("bundle-identifier", versions[Integer.parseInt(splitURI[4])].getTrueBundleID());
            metadata.put("bundle-version", splitURI[3]);
            metadata.put("kind", "software");
            metadata.put("title", app.getName());
            item.put("assets", new NSArray(asset));
            item.put("metadata", metadata);
            root.put("items", new NSArray(new NSDictionary[] {item}));
            byte[] bytes = root.toXMLPropertyList().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/getAppVersionLinks/").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("X-Robots-Tag", "noindex");
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            if (Removals.appIsRemoved(splitURI[2])) {
                Removals.RemovalData removal = Removals.removalDataForApp(splitURI[2]);
                byte[] bytes;
                if (removal == null) bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                else bytes = errorPages.removalBytes(headerTag, removal);
                exchange.sendResponseHeaders(removal == null ? 404 : removal.httpCode, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            App app = AppList.getAppByBundleID(splitURI[2]);
            if (app == null) {
                byte[] bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            out.append(Templates.generateBasicHeader(app.getName() + " " + splitURI[3], headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div style=\"height:57px;overflow:hidden\"><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                    .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                    .append(app.getBundleID()).append("'\"><strong style=\"padding:.5em 0;line-height:57px\"><center>").append(cutStringTo(app.getName(), 20))
                    .append("</center></strong></div></div><div><div>").append(app.getDeveloper())
                    .append("</div></div><div><div style=\"overflow:auto\">Version ").append(splitURI[3])
                    .append("<span style=\"float:right\">Requires iOS ").append(app.getCompatibleVersion(splitURI[3]))
                    .append("</span></div></div><a href=\"javascript:history.back()\"><div><div>Go Back</div></div></a></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchange.getRequestURI().toString())
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            App.VersionLink[] versions = app.getLinksForVersion(splitURI[3]);
            for (int i = 0; i < versions.length; i++) {
                out.append("<label>#").append(i + 1).append(", ").append(versions[i].getUrl().split("//")[1].split("/")[0]);
                if (versions[i].getUrl().split("//")[1].split("/")[0].contains("archive.org"))
                    out.append(", ").append(versions[i].getUrl().split("//")[1].split("/")[2]);
                if (versions[i].getUrl().startsWith("https"))
                    out.append(", SSL");
                if (versions[i].getBinary() != null) {
                    HashMap<CPUarch, Boolean> supportMatrix = versions[i].getBinary().getEncryptionMatrix();
                    if (!supportMatrix.keySet().isEmpty()) {
                        out.append("<br>Supports: ");
                        for (CPUarch arch : supportMatrix.keySet()) {
                            out.append(arch.name());
                            if (supportMatrix.get(arch)) {
                                out.append(" (Encrypted)");
                            }
                            out.append(", ");
                        }
                        out.deleteCharAt(out.length() - 2);
                    } else {
                        out.append("<br>Mach-O Error");
                    }
                } else {
                    out.append("<br>Mach-O Error");
                }
                out.append("</label><fieldset><a href=\"").append(versions[i].getUrl())
                        .append("\"><div><div>Direct Download <small style=\"font-size:x-small\">").append(versions[i].getSize())
                        .append("</small></div></div></a>");
                if (iOS_connection || userAgent.contains("Macintosh"))
                    out.append("<a href=\"itms-services://?action=download-manifest&url=https://").append(serverName)
                            .append("/generateInstallManifest/").append(splitURI[2]).append("/").append(splitURI[3]).append("/").append(i)
                            .append("\"><div><div>iOS Direct Install <small style=\"font-size:x-small\">Requires AppSync</small></div></div></a>");
                if (iOS_connection) {
                    if (App.isVersionLater(iOS_ver, "12.2"))
                        out.append("<a href=\"itms-services://?action=download-manifest&url=").append(repeaterPrefix)
                                .append("https://").append(serverName).append("/generateProxiedInstallManifest/")
                                .append(splitURI[2]).append("/").append(splitURI[3]).append("/").append(i)
                                .append("\"><div><div>iOS Proxied Install <small style=\"font-size:x-small\">Requires AppSync</small></div></div></a>");
                    if ((App.isVersionLater("14.0", iOS_ver) && App.isVersionLater(iOS_ver, "16.6.1")) || (iOS_ver.startsWith("17.0") && iOS_ver.endsWith(".0")))
                        out.append("<a href=\"apple-magnifier://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with TrollStore</div></div></a>");
                    if (App.isVersionLater("9.0", iOS_ver) && App.isVersionLater(iOS_ver, "15.-1"))
                        out.append("<a href=\"reprovision://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with ReProvision Reborn</div></div></a>");
                    if (App.isVersionLater("12.2", iOS_ver))
                        out.append("<a href=\"altstore://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with AltStore Classic</div></div></a>");
                    if (App.isVersionLater("14.0", iOS_ver))
                        out.append("<a href=\"sidestore://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with SideStore</div></div></a>");
                }
                out.append("</fieldset>");
            }
            out.append("</panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        
        server.createContext("/debug/getAppVersionLinks/").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            if (Removals.appIsRemoved(splitURI[3])) {
                Removals.RemovalData removal = Removals.removalDataForApp(splitURI[3]);
                byte[] bytes;
                if (removal == null) bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                else bytes = errorPages.removalBytes(headerTag, removal);
                exchange.sendResponseHeaders(removal == null ? 404 : removal.httpCode, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            App app = AppList.getAppByBundleID(splitURI[3]);
            if (app == null) {
                byte[] bytes = errorPages.app404.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, bytes.length);
                if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
                exchange.close();
                return;
            }
            out.append(Templates.generateBasicHeader(app.getName() + " " + splitURI[4], headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div style=\"height:57px;overflow:hidden\"><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                    .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                    .append(app.getBundleID()).append("'\"><strong style=\"padding:.5em 0;line-height:57px\"><center>").append(cutStringTo(app.getName(), 20))
                    .append("</center></strong></div></div><div><div>").append(app.getDeveloper())
                    .append("</div></div><div><div style=\"overflow:auto\">Version ").append(splitURI[4])
                    .append("<span style=\"float:right\">Requires iOS ").append(app.getCompatibleVersion(splitURI[4]))
                    .append("</span></div></div><div><div>Debug Mode</div></div><a href=\"javascript:history.back()\"><div><div>Go Back</div></div></a></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchange.getRequestURI().toString())
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            App.VersionLink[] versions = app.getLinksForVersion(splitURI[4]);
            for (int i = 0; i < versions.length; i++) {
                out.append("<label>#").append(i + 1).append(", ").append(versions[i].getUrl().split("//")[1].split("/")[0]);
                if (versions[i].getUrl().split("//")[1].split("/")[0].contains("archive.org"))
                    out.append(", ").append(versions[i].getUrl().split("//")[1].split("/")[2]);
                if (versions[i].getUrl().startsWith("https"))
                    out.append(", SSL");
                if (versions[i].getBinary() != null) {
                    HashMap<CPUarch, Boolean> supportMatrix = versions[i].getBinary().getEncryptionMatrix();
                    if (!supportMatrix.keySet().isEmpty()) {
                        out.append("<br>Supports: ");
                        for (CPUarch arch : supportMatrix.keySet()) {
                            out.append(arch.name());
                            if (supportMatrix.get(arch)) {
                                out.append(" (Encrypted)");
                            }
                            out.append(", ");
                        }
                        out.deleteCharAt(out.length() - 2);
                    } else {
                        out.append("<br>Mach-O Error");
                    }
                } else {
                    out.append("<br>Mach-O Error");
                }
                out.append("</label><fieldset><a href=\"").append(versions[i].getUrl())
                        .append("\"><div><div>Direct Download <small style=\"font-size:x-small\">").append(versions[i].getSize())
                        .append("</small></div></div></a>");
                if (iOS_connection || userAgent.contains("Macintosh"))
                    out.append("<a href=\"itms-services://?action=download-manifest&url=https://").append(serverName)
                            .append("/generateInstallManifest/").append(splitURI[3]).append("/").append(splitURI[4]).append("/").append(i)
                            .append("\"><div><div>iOS Direct Install <small style=\"font-size:x-small\">Requires AppSync</small></div></div></a>");
                if (iOS_connection) {
                    if (App.isVersionLater(iOS_ver, "12.2"))
                        out.append("<a href=\"itms-services://?action=download-manifest&url=").append(repeaterPrefix)
                                .append("https://").append(serverName).append("/generateProxiedInstallManifest/")
                                .append(splitURI[3]).append("/").append(splitURI[4]).append("/").append(i)
                                .append("\"><div><div>iOS Proxied Install <small style=\"font-size:x-small\">Requires AppSync</small></div></div></a>");
                    if ((App.isVersionLater("14.0", iOS_ver) && App.isVersionLater(iOS_ver, "16.6.1")) || (iOS_ver.startsWith("17.0") && iOS_ver.endsWith(".0")))
                        out.append("<a href=\"apple-magnifier://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with TrollStore</div></div></a>");
                    if (App.isVersionLater("9.0", iOS_ver) && App.isVersionLater(iOS_ver, "15.-1"))
                        out.append("<a href=\"reprovision://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with ReProvision Reborn</div></div></a>");
                    if (App.isVersionLater("12.2", iOS_ver))
                        out.append("<a href=\"altstore://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with AltStore Classic</div></div></a>");
                    if (App.isVersionLater("14.0", iOS_ver))
                        out.append("<a href=\"sidestore://install?url=").append(versions[i].getUrl())
                                .append("\"><div><div>Install with SideStore</div></div></a>");
                }
                out.append("</fieldset>");
            }
            out.append("<label>App Version JSON</label><fieldset><div><div style=\"font-size:xx-small\">")
                    .append(app.getJSONForVersion(splitURI[4])).append("</fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/stats").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            out.append(Templates.generateBasicHeader("Server Stats", headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div><center><strong>Server Stats</strong></center></div></div><div><div><form action=\"searchPost\"><input type\"text\" name=\"search\" value=\"\" style=\"-webkit-appearance:none;border-bottom:1px solid #999\" placeholder=\"Search\"><button style=\"float:right;background:none\" type=\"submit\"><img class=\"search\" src=\"/searchIcon\"></button></form></div></div><a href=\"/\"><div><div>Return to Homepage</div></div></a></fieldset><label>Stats</label><fieldset>");
            List<App> apps = AppList.searchApps("");
            out.append("<div><div style=\"overflow:auto\">App Count<span style=\"float:right\">").append(apps.size())
                    .append("</span></div></div><div><div style=\"overflow:auto\">Version Count<span style=\"float:right\">")
                    .append(apps.parallelStream().mapToLong(app -> app.getSupportedAppVersions("99999999").length).sum())
                    .append("</span></div></div><div><div style=\"overflow:auto\">URL Count<span style=\"float:right\">")
                    .append(apps.parallelStream().mapToLong(app -> app.getAllUrls().size()).sum())
                    .append("</span></div></div></fieldset><label>Your Device</label><fieldset><div><div style=\"overflow:auto\">iOS Device?<span style=\"float:right\">")
                    .append(iOS_connection ? "Yes" : "No").append("</span></div></div>");
            if (iOS_connection) out.append("<div><div style=\"overflow:auto\">iOS Version<span style=\"float:right\">")
                    .append(iOS_ver).append("</span></div></div>");
            else out.append("<div><div style=\"overflow:auto\">macOS Device?<span style=\"float:right\">")
                    .append(userAgent.contains("Macintosh") ? "Yes" : "No").append("</span></div></div>");
            try {
                String final_iOS_ver = iOS_ver;
                List<App> appsForDevice = AppList.listAppsThatSupportVersion(iOS_ver);
                StringBuilder temp = new StringBuilder();
                temp.append("<div><div style=\"overflow:auto\">Searchable App Count<span style=\"float:right\">").append(appsForDevice.size())
                        .append("</span></div></div><div><div style=\"overflow:auto\">Searchable Version Count<span style=\"float:right\">")
                        .append(apps.parallelStream().mapToLong(app -> app.getSupportedAppVersions(final_iOS_ver).length).sum())
                        .append("</span></div></div><div><div style=\"overflow:auto\">Searchable URL Count<span style=\"float:right\">")
                        .append(apps.parallelStream().mapToLong(app -> app.getAllUrlsForVersion(final_iOS_ver).size()).sum())
                        .append("</span></div></div>");
                out.append(temp);
            } catch (Exception e) {
                out.append("<div><div>Searchable Count Error</div></div>");
                e.printStackTrace();
            }
            out.append("</fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        /* // No Longer Needed
        server.createContext("/htmlSitemap").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            out.append(Templates.generateBasicHeader("HTML Sitemap", headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div><strong>HTML Sitemap</strong></div></div>");
            out.append("<a href=\"https://").append(serverName).append("/\"><div><div>Homepage</div></div></a></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchange.getRequestURI().toString())
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            for (App app : AppList.searchApps("", iOS_ver)) {
                out.append("<label>").append(app.getBundleID()).append("</label><fieldset class=\"iconList\"><a href=\"getAppVersions/")
                        .append(app.getBundleID()).append("\"><div><div><img loading=\"lazy\" class=\"appIcon\" src=\"getAppIcon/")
                        .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                        .append(app.getBundleID()).append("'\"><center>").append(cutStringTo(app.getName(), 15))
                        .append("</center></div></div></a>");
                for (String version : app.getSupportedAppVersions(iOS_ver))
                    out.append("<a href=\"/getAppVersionLinks/").append(app.getBundleID()).append("/").append(version)
                            .append("\"><div><div>").append(version).append("</div></div></a>");
                out.append("</fieldset>");
            }
            out.append("</panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });*/
        server.createContext("/sitemap").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            out.append("https://").append(serverName).append("/\n");
            out.append("https://").append(serverName).append("/stats\n");
            for (String bundleID : featuredApps) {
                if (AppList.getAppByBundleID(bundleID) != null) {
                    out.append("https://").append(serverName).append("/getAppVersions/").append(bundleID).append("\n");
                }
            }
            outgoingHeaders.set("Content-Type", "text/plain");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/debug/searchPost").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("\\?");
            outgoingHeaders.set("Location", "/debug/search/" + URLEncoder.encode(splitURI[1].substring(7), StandardCharsets.UTF_8.name()));
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(308, 0);
            exchange.close();
        });
        server.createContext("/searchPost").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("\\?");
            outgoingHeaders.set("Location", "/search/" + URLEncoder.encode(splitURI[1].substring(7), StandardCharsets.UTF_8.name()));
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(308, 0);
            exchange.close();
        });
        server.createContext("/debug/search").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            String query;
            try {
                query = splitURI[3];
            } catch (IndexOutOfBoundsException e) {
                query = "";
            }
            out.append(Templates.generateBasicHeader("Search: " + query, headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div><center><strong>Search iOS Apps</strong></center></div></div><div><div>Debug Mode<small style=\"font-size:x-small\"><br>Relevance Cutoff: ")
                    .append(AppList.getSearchRelevanceCutoff(query)).append("</small></div></div><div><div><form action=\"/debug/searchPost\"><input type\"text\" name=\"search\" value=\"").append(query)
                    .append("\" style=\"-webkit-appearance:none;border-bottom:1px solid #999\" placeholder=\"Search\"><button style=\"float:right;background:none\" type=\"submit\"><img class=\"search\" src=\"/searchIcon\"></button></form></div></div><a href=\"javascript:history.back()\"><div><div>Go Back</div></div></a></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchange.getRequestURI().toString())
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            if (!query.isEmpty()) {
                out.append("<label>Search Results</label><fieldset class=\"iconList\">");
                List<AppList.SearchResult> apps = AppList.searchAppsWithWeights(query, iOS_ver);
                if (apps.isEmpty()) {
                    out.append("<div><div>Couldn't find anything!</div></div><div><div>Make sure you've typed everything correctly, or try shortening your query.</div></div>");
                } else {
                    AppList.SearchResult app;
                    int s = apps.size();
                    for (int i = 0; i < Math.min(30, s); i++) {
                        app = apps.remove(0);
                        out.append("<a href=\"/debug/getAppVersions/").append(app.app.getBundleID())
                                .append("\"><div><div><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                                .append(app.app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                                .append(app.app.getBundleID()).append("'\"><center style=\"line-height: 11px\"><br>").append(cutStringTo(app.app.getName(), 15))
                                .append("<br><small style=\"font-size:x-small\">").append(app.app.getBundleID()).append("<br>").append(app.resultPossibility).append("</small></center></div></div></a>");
                    }
                }
                out.append("</fieldset>");
            }
            out.append("<fieldset><a href=\"/debug\"><div><div>Return to Homepage</div></div></a></fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/search").setHandler(exchange -> {
            StringBuilder out = new StringBuilder();
            Headers incomingHeaders = exchange.getRequestHeaders();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            String iOS_ver = "99999999";
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                iOS_ver = "";
                for (int index = 0; index <= end_index; index++)
                    iOS_ver = iOS_ver + iOS_ver_split[index] + ".";
                if (iOS_ver.indexOf('.') == iOS_ver.lastIndexOf('.')) iOS_ver = iOS_ver + "0";
                else iOS_ver = iOS_ver.substring(0, iOS_ver.length() - 1);
            }
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            String[] splitURI = URLDecoder.decode(exchange.getRequestURI().toString(), StandardCharsets.UTF_8.name()).split("/");
            String query;
            try {
                query = splitURI[2];
            } catch (IndexOutOfBoundsException e) {
                query = "";
            }
            out.append(Templates.generateBasicHeader("Search: " + query, headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div><center><strong>Search iOS Apps</strong></center></div></div><div><div><form action=\"/searchPost\"><input type\"text\" name=\"search\" value=\"").append(query)
                    .append("\" style=\"-webkit-appearance:none;border-bottom:1px solid #999\" placeholder=\"Search\"><button style=\"float:right;background:none\" type=\"submit\"><img class=\"search\" src=\"/searchIcon\"></button></form></div></div><a href=\"javascript:history.back()\"><div><div>Go Back</div></div></a></fieldset>");
            if (recentUrlUpdate)
                out.append("<fieldset style=\"background-color:#fcc\"><a href=\"http://")
                        .append(serverName).append(exchange.getRequestURI().toString())
                        .append("\"><div><div>The location of this website has changed! The new link is ")
                        .append(serverName).append("</div></div></a></fieldset>");
            if (!query.isEmpty()) {
                out.append("<label>Search Results</label><fieldset class=\"iconList\">");
                List<App> apps = AppList.searchApps(query, iOS_ver);
                if (apps.isEmpty()) {
                    out.append("<div><div>Couldn't find anything!</div></div><div><div>Make sure you've typed everything correctly, or try shortening your query.</div></div>");
                } else {
                    App app;
                    int s = apps.size();
                    for (int i = 0; i < Math.min(30, s); i++) {
                        app = apps.remove(0);
                        out.append("<a href=\"/getAppVersions/").append(app.getBundleID())
                                .append("\"><div><div><img loading=\"lazy\" class=\"appIcon\" src=\"/getAppIcon/")
                                .append(app.getBundleID()).append("\" onerror=\"this.onerror=null;this.src='/getProxiedAppIcon/")
                                .append(app.getBundleID()).append("'\"><center>").append(cutStringTo(app.getName(), 15))
                                .append("</center></div></div></a>");
                    }
                }
                out.append("</fieldset>");
            }
            out.append("<fieldset><a href=\"/\"><div><div>Return to Homepage</div></div></a></fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            outgoingHeaders.set("Cache-Control", "no-cache");
            exchange.sendResponseHeaders(200, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/searchIcon").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            Headers incomingHeaders = exchange.getRequestHeaders();
            String userAgent = incomingHeaders.get("user-agent").get(0);
            boolean iOS_connection = userAgent.contains("iPhone OS") || userAgent.contains("iPad");
            boolean macOS_connection = userAgent.contains("Macintosh");
            boolean modernOS = false;
            if (iOS_connection) {
                String[] split1 = userAgent.split("like Mac OS X");
                String[] split2 = split1[0].split(" ");
                String ver = "";
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                for (int index = 0; index <= end_index; index++)
                    ver = ver + iOS_ver_split[index] + ".";
                ver = ver.substring(0, ver.length() - 1);
                modernOS = App.isVersionLater("7.0", ver);
            }
            if (macOS_connection) {
                String[] split1 = userAgent.split("AppleWebKit");
                String[] split2 = split1[0].split("\\)")[0].split(" ");
                String ver = "";
                String[] iOS_ver_split = split2[split2.length - 1].split("_");
                int end_index = iOS_ver_split.length - 1;
                while (end_index > 0 && iOS_ver_split[end_index].equals("0")) end_index--;
                for (int index = 0; index <= end_index; index++)
                    ver = ver + iOS_ver_split[index] + ".";
                ver = ver.substring(0, ver.length() - 1);
                modernOS = App.isVersionLater("10.10", ver);
            }
            outgoingHeaders.set("Content-Type", "image/jpeg");
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(200, (modernOS ? searchIcon7 : searchIcon).length);
            exchange.getResponseBody().write(modernOS ? searchIcon7 : searchIcon);
            exchange.close();
        });
        server.createContext("/icon").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "image/png");
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(200, mainicon.length);
            exchange.getResponseBody().write(mainicon);
            exchange.close();
        });
        server.createContext("/icon32").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "image/png");
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(200, icon32.length);
            exchange.getResponseBody().write(icon32);
            exchange.close();
        });
        server.createContext("/icon16").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "image/png");
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(200, icon16.length);
            exchange.getResponseBody().write(icon16);
            exchange.close();
        });
        server.createContext("/favicon.ico").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "image/vnd.microsoft.icon");
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(200, favicon.length);
            exchange.getResponseBody().write(favicon);
            exchange.close();
        });
        server.createContext("/getIconMask7").setHandler(exchange -> {
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "image/svg+xml");
            outgoingHeaders.set("Cache-Control", "max-age=172800,immutable");
            exchange.sendResponseHeaders(200, iconMask7.length);
            exchange.getResponseBody().write(iconMask7);
            exchange.close();
        });
        server.createContext("/reload").setHandler(exchange -> {
            boolean didReload = true;
            boolean unknownTime = false;
            StringBuilder out = new StringBuilder();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            outgoingHeaders.set("Cache-Control", "no-cache");
            if (isReloading.compareAndSet(false, true)) {
                try {
                    if (!allowReload || (lastReload + 1000 * 60 * 30) > System.currentTimeMillis()) {
                        didReload = false;
                        unknownTime = !allowReload;
                    } else {
                        AppList.loadAppDatabaseFile(Main.databaseLocation);
                        lastReload = System.currentTimeMillis();
                    }
                } finally {
                    isReloading.set(false);
                }
            } else {
                didReload = false;
                unknownTime = true;
            }
            out.append(Templates.generateBasicHeader("Database Reload", headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div><center><strong>")
                    .append(didReload ? "Database Reload Successful" : "Reload Too Quick")
                    .append("</strong></center></div></div>");
            if (!didReload) {
                if (unknownTime) out.append("<div><div>Please try again later.</div></div>");
                else {
                    out.append("<div><div>Please try again in ")
                            .append(((lastReload + 1000 * 60 * 30) - System.currentTimeMillis()) / 1000)
                            .append(" seconds.</div></div>");
                }
            }
            out.append("</fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(didReload ? 200 : 429, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.createContext("/reloadRemovals").setHandler(exchange -> {boolean didReload = true;
            StringBuilder out = new StringBuilder();
            Headers outgoingHeaders = exchange.getResponseHeaders();
            outgoingHeaders.set("Content-Type", "text/html; charset=utf-8");
            outgoingHeaders.set("Cache-Control", "no-cache");
            if ((lastRemovalsReloadTime + 1000 * 60 * 5) > System.currentTimeMillis()) {
                didReload = false;
            } else {
                Removals.reloadRemovals(Main.removalsLocation);
                lastRemovalsReloadTime = System.currentTimeMillis();
            }
            out.append(Templates.generateBasicHeader("Removals Reload", headerTag))
                    .append("<body class=\"pinstripe\"><panel><fieldset><div><div><center><strong>")
                    .append(didReload ? "Removals Reload Successful" : "Reload Too Quick")
                    .append("</strong></center></div></div>");
            if (!didReload) {
                out.append("<div><div>Please try again in ")
                        .append(((lastRemovalsReloadTime + 1000 * 60 * 5) - System.currentTimeMillis()) / 1000)
                        .append(" seconds.</div></div>");
            }
            out.append("</fieldset></panel></body></html>");
            byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(didReload ? 200 : 429, bytes.length);
            if (!exchange.getRequestMethod().equalsIgnoreCase("HEAD")) exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }
    
    public void startServer() {
        server.start();
    }
    
    private String cutStringTo(String str, int len) {
        str = str.trim();
        if (str.length() < len) {
            return str;
        }
        return (str.substring(0, len).trim()) + "...";
    }
}
