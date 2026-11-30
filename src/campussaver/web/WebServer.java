package campussaver.web;

import campussaver.model.BudgetPlan;
import campussaver.model.ExpenseTransaction;
import campussaver.model.StudentUser;
import campussaver.model.Transaction;
import campussaver.service.AIService;
import campussaver.service.BudgetService;
import campussaver.service.CurrencyService;
import campussaver.service.PredictorService;
import campussaver.service.SponsorReportService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.file.Files;

/** Tiny local web server: serves files from web/ and the /api/... endpoints. */
public class WebServer {

    private static final int PORT = 8080;
    private static final String WEB_DIR = "web";
    private HttpServer server;
    private final CurrencyService currency = new CurrencyService();

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
        currency.loadRates();
        server.createContext("/api/ping", ex -> {
            try {
                send(ex, 200, "application/json; charset=utf-8", "{\"status\":\"ok\"}");
            } catch (Exception e) {
                send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"server error\"}");
            }
        });
        server.createContext("/api/budget", this::handleBudget);
        server.createContext("/api/tips", this::handleTips);
        server.createContext("/api/survival", this::handleSurvival);
        server.createContext("/api/sponsor-report", this::handleSponsorReport);
        server.createContext("/api/rates/refresh", this::handleRates);
        server.createContext("/", this::serveStatic);
        server.start();
    }
    
    private void handleRates(HttpExchange ex) throws IOException {
        try {
            String q = ex.getRequestURI().getRawQuery();
            String[] codes = currency.getCodes();
            String amountText = param(q, "amount", "");
            long amount = 0;
            String from = param(q, "from", "MYR").toUpperCase();
            String to = param(q, "to", "USD").toUpperCase();
            boolean convert = !amountText.isEmpty();
            if (convert) {
                amount = num(q, "amount", "0");
                if (amount < 0 || !hasCode(codes, from) || !hasCode(codes, to)) {
                    send(ex, 400, "application/json; charset=utf-8",
                            "{\"error\":\"amount must be cents >= 0; from and to must be known currency codes\"}");
                    return;
                }
            }
            boolean refreshed = false;
            if (!"false".equalsIgnoreCase(param(q, "refresh", "true"))) {
                refreshed = currency.refreshLiveRates();
            }
            StringBuilder sb = new StringBuilder("{\"refreshed\":" + refreshed
                    + ",\"message\":\"" + esc(currency.getLastRefreshMessage()) + "\",\"rates\":[");
            codes = currency.getCodes();
            for (int i = 0; i < codes.length; i++) {
                if (i > 0) sb.append(",");
                sb.append("{\"code\":\"").append(esc(codes[i])).append("\",\"rate\":")
                  .append(rateText(currency.convert(10000, "MYR", codes[i]))).append("}");
            }
            sb.append("]");
            if (convert) {
                sb.append(",\"converted\":{\"from\":\"").append(esc(from))
                  .append("\",\"to\":\"").append(esc(to))
                  .append("\",\"amountCents\":").append(amount)
                  .append(",\"resultCents\":").append(currency.convert(amount, from, to)).append("}");
            }
            sb.append("}");
            send(ex, 200, "application/json; charset=utf-8", sb.toString());
        } catch (Exception e) {
            send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"server error\"}");
        }
    }

    private static boolean hasCode(String[] codes, String code) {
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equalsIgnoreCase(code)) return true;
        }
        return false;
    }

    /** 2100 -> "0.2100" (rates are stored x10000). */
    private static String rateText(long r) {
        String frac = String.valueOf(r % 10000);
        while (frac.length() < 4) frac = "0" + frac;
        return (r / 10000) + "." + frac;
    }
    private void handleSurvival(HttpExchange ex) throws IOException {
        try {
            String q = ex.getRequestURI().getRawQuery();
            String living = StudentUser.COMMUTER.equalsIgnoreCase(param(q, "living", ""))
                    ? StudentUser.COMMUTER : StudentUser.HOSTEL;
            long budget = num(q, "budget", "100000");
            long spent = num(q, "spent", "0");
            long day = num(q, "day", "1");
            if (budget <= 0 || spent < 0 || day < 1 || day > 31) {
                send(ex, 400, "application/json; charset=utf-8",
                        "{\"error\":\"budget and spent must be cents (budget > 0), day must be 1-31\"}");
                return;
            }
            StudentUser u = new StudentUser("TEMP", param(q, "name", "Student"),
                    param(q, "currency", "MYR"), living, false, budget);
            PredictorService p = new PredictorService();
            int d = (int) day;
            int runway = p.remainingRunwayDays(u, spent, d);
            boolean low = p.isLowRunway(u, spent, d);
            long remaining = Math.max(0, budget - spent);
            String plan = low ? AIService.survivalPlan(remaining, runway, living) : "";
            send(ex, 200, "application/json; charset=utf-8",
                    "{\"lowRunway\":" + low + ",\"runwayDays\":" + runway
                    + ",\"remainingCents\":" + remaining
                    + ",\"plan\":\"" + escLines(plan) + "\"}");
        } catch (Exception e) {
            send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"server error\"}");
        }
    }
    private void handleSponsorReport(HttpExchange ex) throws IOException {
        try {
            String q = ex.getRequestURI().getRawQuery();
            long budget = num(q, "budget", "100000");
            long academic = num(q, "academic", "0");
            long personal = num(q, "personal", "0");
            if (budget <= 0 || academic < 0 || personal < 0) {
                send(ex, 400, "application/json; charset=utf-8",
                        "{\"error\":\"budget must be > 0; academic and personal must be cents >= 0\"}");
                return;
            }
            StudentUser u = new StudentUser("TEMP", param(q, "name", "Student"),
                    param(q, "currency", "MYR"), StudentUser.HOSTEL, false, budget);
            Transaction[] tx = new Transaction[2];
            int n = 0;
            if (academic > 0) {
                tx[n++] = new ExpenseTransaction("T1", "TEMP", academic, "2026-11-30",
                        "Academic spending", "Books", true);
            }
            if (personal > 0) {
                tx[n++] = new ExpenseTransaction("T2", "TEMP", personal, "2026-11-30",
                        "Personal spending", "Food", false);
            }
            String report = SponsorReportService.buildReport(u, tx, n);
            long total = academic + personal;
            int academicPercent = total == 0 ? 0 : (int) ((academic * 100 + total / 2) / total);
            String[] lines = report.split("\n", -1);
            StringBuilder rb = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) rb.append("\\n");
                rb.append(esc(lines[i]));
            }
            send(ex, 200, "application/json; charset=utf-8",
                    "{\"totalCents\":" + total + ",\"academicCents\":" + academic
                    + ",\"personalCents\":" + personal + ",\"academicPercent\":" + academicPercent
                    + ",\"report\":\"" + rb + "\"}");
        } catch (Exception e) {
            send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"server error\"}");
        }
    }
    
    private void handleTips(HttpExchange ex) throws IOException {
        try {
            String q = ex.getRequestURI().getRawQuery();
            String living = StudentUser.COMMUTER.equalsIgnoreCase(param(q, "living", ""))
                    ? StudentUser.COMMUTER : StudentUser.HOSTEL;
            long budget = num(q, "budget", "100000");
            long spent = num(q, "spent", "0");
            long day = num(q, "day", "1");
            if (budget <= 0 || spent < 0 || day < 1 || day > 31) {
                send(ex, 400, "application/json; charset=utf-8",
                        "{\"error\":\"budget and spent must be cents (budget > 0), day must be 1-31\"}");
                return;
            }
            StudentUser u = new StudentUser("TEMP", param(q, "name", "Student"),
                    param(q, "currency", "MYR"), living, false, budget);
            PredictorService p = new PredictorService();
            int d = (int) day;
            long projected = p.projectedMonthEnd(spent, d);
            int runway = p.remainingRunwayDays(u, spent, d);
            boolean over = p.isOverspending(u, spent, d);
            boolean low = p.isLowRunway(u, spent, d);
            String tip = AIService.tips(budget, spent, projected, runway);
            send(ex, 200, "application/json; charset=utf-8",
                    "{\"overspending\":" + over + ",\"projectedCents\":" + projected
                    + ",\"runwayDays\":" + runway + ",\"lowRunway\":" + low
                    + ",\"tip\":\"" + escLines(tip) + "\"}");
        } catch (Exception e) {
            send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"server error\"}");
        }
    }

    /** Reads a whole number from the query; returns -1 if it is not a valid number. */
    private static long num(String query, String key, String def) {
        try {
            return Long.parseLong(param(query, key, def));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void handleBudget(HttpExchange ex) throws IOException {
        try {
            String q = ex.getRequestURI().getRawQuery();
            String living = param(q, "living", StudentUser.HOSTEL);
            if (StudentUser.COMMUTER.equalsIgnoreCase(living)) living = StudentUser.COMMUTER;
            else living = StudentUser.HOSTEL;
            boolean scholarship = "true".equalsIgnoreCase(param(q, "scholarship", "false"));
            long budget;
            try {
                budget = Long.parseLong(param(q, "budget", "100000"));
            } catch (NumberFormatException e) {
                budget = -1;
            }
            if (budget <= 0) {
                send(ex, 400, "application/json; charset=utf-8", "{\"error\":\"budget must be a positive number of cents\"}");
                return;
            }
            StudentUser u = new StudentUser("TEMP", param(q, "name", "Student"),
                    param(q, "currency", "MYR"), living, scholarship, budget);
            BudgetPlan p = BudgetService.buildFromAI(u);
            StringBuilder sb = new StringBuilder("{\"categories\":[");
            for (int i = 0; i < p.getCount(); i++) {
                if (i > 0) sb.append(",");
                sb.append("{\"name\":\"").append(esc(p.getCategory(i)))
                  .append("\",\"percent\":").append(p.getPercent(i)).append("}");
            }
            sb.append("]}");
            send(ex, 200, "application/json; charset=utf-8", sb.toString());
        } catch (Exception e) {
            send(ex, 500, "application/json; charset=utf-8", "{\"error\":\"server error\"}");
        }
    }

    /** Reads one value from a raw query string; returns def if missing or blank. */
    private static String param(String query, String key, String def) {
        if (query == null) return def;
        String[] pairs = query.split("&");
        for (int i = 0; i < pairs.length; i++) {
            int eq = pairs[i].indexOf('=');
            if (eq > 0 && pairs[i].substring(0, eq).equals(key)) {
                try {
                    String v = URLDecoder.decode(pairs[i].substring(eq + 1), "UTF-8").trim();
                    return v.isEmpty() ? def : v;
                } catch (Exception e) {
                    return def;
                }
            }
        }
        return def;
    }
    /** Like esc(), but keeps line breaks as \n in the JSON. */
    private static String escLines(String s) {
        String[] lines = s.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) sb.append("\\n");
            sb.append(esc(lines[i]));
        }
        return sb.toString();
    }
    private static String esc(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c < 0x20) sb.append(' ');
            else sb.append(c);
        }
        return sb.toString();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private void serveStatic(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            if (path.equals("/")) {
                path = "/index.html";
            }
            File root = new File(WEB_DIR).getCanonicalFile();
            File f = new File(WEB_DIR + path).getCanonicalFile();
            if (path.contains("..") || !f.getPath().startsWith(root.getPath()) || !f.isFile()) {
                send(ex, 404, "text/plain; charset=utf-8", "Not found");
                return;
            }
            byte[] data = Files.readAllBytes(f.toPath());
            ex.getResponseHeaders().set("Content-Type", mime(path));
            ex.sendResponseHeaders(200, data.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(data);
            }
        } catch (Exception e) {
            send(ex, 500, "text/plain; charset=utf-8", "Server error");
        }
    }

    private static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] data = body.getBytes("UTF-8");
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, data.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(data);
        }
    }

    private static String mime(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (path.endsWith(".json")) return "application/json; charset=utf-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        return "application/octet-stream";
    }

    public static void main(String[] args) throws IOException {
        new WebServer().start();
        System.out.println("CampusSaver running at http://localhost:" + PORT);
    }
}