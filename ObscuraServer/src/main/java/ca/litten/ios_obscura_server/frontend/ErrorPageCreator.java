package ca.litten.ios_obscura_server.frontend;

import ca.litten.ios_obscura_server.Main;
import ca.litten.ios_obscura_server.Removals;

import java.nio.charset.StandardCharsets;

public class ErrorPageCreator {
    
    public final String app404;
    public final String general404;
    public final String overloaded;
    public final String legalPage;
    
    public ErrorPageCreator(String headerTag) {
        app404 = "<!DOCTYPE html>\n<html class=\"cytyle-flat\"><head><meta charset=utf-8><title>Nonexistent App</title><link rel=\"apple-touch-icon\" sizes=\"1024x1024\" href=\"/icon\"><link rel=\"icon\" type=\"image/png\" sizes=\"32x32\" href=\"/icon32\"><link rel=\"icon\" type=\"image/png\" sizes=\"16x16\" href=\"/icon16\"><meta name=\"viewport\" content=\"initial-scale=1.0,width=device-width\"><style>@import url(/getCSS)</style>"
            + headerTag + "</head><body class=pinstripe><panel><fieldset><div><div><strong><center>Error 404</center></strong></div></div><div><div>That app doesn't exist. At least, it isn't part of iOS Obscura or another indexed web location.</div></div><a href=https://discord.gg/rTJ9zxjMu3><div><div>Have the app?<br>Join the iOS Obscura discord!</div></div></a><div><div><form action=/searchPost><input name=search placeholder=Search style=\"-webkit-appearance:none;border-bottom:1px solid #999\"> <button style=\"float:right;background:0 0\" type=submit><img src=/searchIcon style=height:18px;border-radius:50%></button></form></div></div><a href=javascript:history.back()><div><div>Go Back</div></div></a><a href=\"/\"><div><div>Return to Homepage</div></div></a></fieldset></panel></body></html>";
        general404 = "<!DOCTYPE html>\n<html class=\"cytyle-flat\"><head><meta charset=utf-8><title>Error 404</title><link rel=\"apple-touch-icon\" sizes=\"1024x1024\" href=\"/icon\"><link rel=\"icon\" type=\"image/png\" sizes=\"32x32\" href=\"/icon32\"><link rel=\"icon\" type=\"image/png\" sizes=\"16x16\" href=\"/icon16\"><meta name=\"viewport\" content=\"initial-scale=1.0,width=device-width\"><style>@import url(/getCSS);</style>"
                + headerTag + "</head><body class=pinstripe><panel><fieldset><div><div><strong><center>Error 404</center></strong></div></div><div><div>That location doesn't exist.</div></div><a href=https://discord.gg/rTJ9zxjMu3><div><div>Have any legacy iOS apps?<br>Join the iOS Obscura discord!</div></div></a><div><div><form action=/searchPost><input name=search placeholder=Search style=\"-webkit-appearance:none;border-bottom:1px solid #999\"> <button style=\"float:right;background:0 0\" type=submit><img src=/searchIcon style=height:18px;border-radius:50%></button></form></div></div><a href=javascript:history.back()><div><div>Go Back</div></div></a><a href=\"/\"><div><div>Return to Homepage</div></div></a></fieldset></panel></body></html>";
        overloaded = "<!DOCTYPE html>\n<html class=\"cytyle-flat\"><head><meta charset=utf-8><title>Server Overloaded</title><link rel=\"apple-touch-icon\" sizes=\"1024x1024\" href=\"/icon\"><link rel=\"icon\" type=\"image/png\" sizes=\"32x32\" href=\"/icon32\"><link rel=\"icon\" type=\"image/png\" sizes=\"16x16\" href=\"/icon16\"><meta name=\"viewport\" content=\"initial-scale=1.0,width=device-width\"><style>@import url(/getCSS);</style>"
                + headerTag + "</head><body class=pinstripe><panel><fieldset><div><div><strong><center>Server Overloaded</center></strong></div></div><div><div>The server is receiving too many requests right now, and can't service yours.<br>Try again in a few minutes.</div></div><a href=javascript:window.location.reload()><div><div>Reload</div></div></a><a href=https://discord.gg/rTJ9zxjMu3><div><div>Have any legacy iOS apps?<br>Join the iOS Obscura discord!</div></div></a></fieldset></panel></body></html>";
        legalPage = "<!DOCTYPE html>\n<html class=\"cytyle-flat\"><head><meta charset=utf-8><title>Legal &amp; DMCA</title>"
                + "<link rel=\"apple-touch-icon\" sizes=\"1024x1024\" href=\"/icon\">"
                + "<link rel=\"icon\" type=\"image/png\" sizes=\"32x32\" href=\"/icon32\">"
                + "<link rel=\"icon\" type=\"image/png\" sizes=\"16x16\" href=\"/icon16\">"
                + "<meta name=\"viewport\" content=\"initial-scale=1.0,width=device-width\">"
                + "<style>@import url(/getCSS);</style>" + headerTag + "</head>"
                + "<body class=\"pinstripe\"><panel>"
                + "<fieldset><div><div><center><strong>Legal &amp; Copyright Information</strong></center></div></div>"
                + "<a href=\"javascript:history.back()\"><div><div>Go Back</div></div></a>"
                + "<a href=\"/\"><div><div>Return to Homepage</div></div></a></fieldset>"
                + "<label>Service Overview</label><fieldset>"
                + "<div><div>This website operates as an automated search index that links to third-party web locations. No application packages (.ipa files) or executable software binaries are hosted, stored, or transmitted by this server.</div></div>"
                + "<div><div>Indexed metadata and cached, low-resolution preview icons are displayed solely for search identification. Removing a listing from this index does not remove content from underlying third-party hosts.</div></div>"
                + "</fieldset>"
                + "<label>Copyright &amp; De-Indexing Requests</label><fieldset>"
                + "<div><div>To request the removal of an indexed app listing, link, or preview icon, send a plain-text notice to: <br><strong>" + Main.removalEmail + "</strong></div></div>"
                + "<div><div>Valid requests are processed promptly by de-indexing the listing and returning an HTTP 451 status on the affected pages.</div></div>"
                + "</fieldset>"

                + "<label>Required Notice Information</label><fieldset>"
                + "<div><div><strong>1. Copyrighted Work:</strong> Identification of the work claimed to be infringed.</div></div>"
                + "<div><div><strong>2. Target Location:</strong> The exact URL(s) or app Bundle ID (e.g., com.example.app) to be de-indexed.</div></div>"
                + "<div><div><strong>3. Contact Info:</strong> Your name, affiliation (if any), and reply email address.</div></div>"
                + "<div><div><strong>4. Good-Faith Statement:</strong> A statement of good-faith belief that the disputed link is not authorized by the copyright owner, its agent, or the law.</div></div>"
                + "<div><div><strong>5. Accuracy &amp; Authority:</strong> A statement that your notice is accurate and that you are the copyright owner or authorized to act on their behalf, signed with your full name.</div></div>"
                + "</fieldset>"

                + "<label>Trademarks</label><fieldset>"
                + "<div><div>All product names, logos, and trademarks belong to their respective owners. This site is not affiliated with or endorsed by Apple Inc. or any listed developer.</div></div>"
                + "</fieldset>"
                + "</panel></body></html>";
    }

    public byte[] removalBytes(String headerTag, Removals.RemovalData removal) {
        StringBuilder out = new StringBuilder();
        out.append("<!DOCTYPE html>\n<html class=\"cytyle-flat\"><head><meta charset=utf-8><title>").append(removal.shortErr)
                .append("</title><link rel=\"apple-touch-icon\" sizes=\"1024x1024\" href=\"/icon\"><link rel=\"icon\" type=\"image/png\" sizes=\"32x32\" href=\"/icon32\"><link rel=\"icon\" type=\"image/png\" sizes=\"16x16\" href=\"/icon16\"><meta name=\"viewport\" content=\"initial-scale=1.0,width=device-width\"><style>@import url(/getCSS)</style>")
                .append(headerTag).append("</head><body class=pinstripe><panel><fieldset><div><div><strong><center>Error ")
                .append(removal.httpCode).append("</center></strong></div></div><div><div>").append(removal.errorText)
                .append("</div></div><div><div><form action=/searchPost><input name=search placeholder=Search style=\"-webkit-appearance:none;border-bottom:1px solid #999\"> <button style=\"float:right;background:0 0\" type=submit><img src=/searchIcon style=height:18px;border-radius:50%></button></form></div></div><a href=javascript:history.back()><div><div>Go Back</div></div></a><a href=\"/\"><div><div>Return to Homepage</div></div></a></fieldset></panel></body></html>");
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }
}
