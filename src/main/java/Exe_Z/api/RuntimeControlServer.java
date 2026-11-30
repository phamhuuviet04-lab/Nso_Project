package Exe_Z.api;

import Exe_Z.admin.AdminService;
import Exe_Z.bot.player.BotPlayer;
import Exe_Z.bot.player.BotPlayerManager;
import Exe_Z.constants.ItemName;
import Exe_Z.convert.Converter;
import Exe_Z.db.jdbc.DbManager;
import Exe_Z.item.Equip;
import Exe_Z.item.Item;
import Exe_Z.item.ItemFactory;
import Exe_Z.item.ItemManager;
import Exe_Z.item.ItemTemplate;
import Exe_Z.item.Mount;
import Exe_Z.map.Map;
import Exe_Z.map.MapManager;
import Exe_Z.map.TileMap;
import Exe_Z.model.Char;
import Exe_Z.option.ItemOption;
import Exe_Z.server.Config;
import Exe_Z.server.GameData;
import Exe_Z.server.GlobalService;
import Exe_Z.server.Server;
import Exe_Z.server.ServerManager;
import Exe_Z.server.WorldBossNotificationService;
import Exe_Z.model.Clazz;
import Exe_Z.skill.Skill;
import Exe_Z.skill.SkillTemplate;
import Exe_Z.stall.StallManager;
import Exe_Z.store.ItemStore;
import Exe_Z.store.StoreManager;
import Exe_Z.task.Task;
import Exe_Z.task.TaskTemplate;
import Exe_Z.util.NinjaUtils;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.JSONValue;
import org.json.simple.parser.JSONParser;
import Exe_Z.constants.SQLStatement;

public final class RuntimeControlServer {

    private static final String HOST = "0.0.0.0";
    private static final int MAX_BODY_BYTES = 128 * 1024;
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();
    private static final long STARTED_AT = System.currentTimeMillis();
    private static final String[] CLASS_NAMES = new String[]{
        "Chưa vào lớp", "Ninja Kiếm", "Ninja Tiêu", "Ninja Kunai", "Ninja Cung", "Ninja Đao", "Ninja Quạt"
    };

    private static String getClassName(int classId) {
        if (classId >= 0 && classId < CLASS_NAMES.length) {
            return CLASS_NAMES[classId];
        }
        return "Chưa vào lớp";
    }

    private static final String BROADCAST_PATH = "/api/control/broadcast";
    private static final String WORLD_BOSS_TEST_PATH = "/api/control/world-boss-test";
    private static final String SHINWA_SYNC_PATH = "/api/control/shinwa-sync";
    private static final String BOTS_LIST_PATH = "/api/control/bots";
    private static final String BOT_START_PATH = "/api/control/bot/start";
    private static final String BOT_STOP_PATH = "/api/control/bot/stop";
    private static final String BOT_ADD_PATH = "/api/control/bot/add";
    private static final String BOT_REMOVE_PATH = "/api/control/bot/remove";
    private static final String BOT_START_ALL_PATH = "/api/control/bot/start-all";

    private static HttpServer server;
    private static HttpServer panelServer;

    private RuntimeControlServer() {
    }

    public static synchronized void start() {
        Config config = Config.getInstance();
        int controlPort = config.getControlPort() > 0 ? config.getControlPort() : 18081;
        if (server == null) {
            try {
                server = HttpServer.create(new InetSocketAddress(HOST, controlPort), 0);
                registerContexts(server);
                server.setExecutor(Executors.newFixedThreadPool(4, runnable -> {
                    Thread thread = new Thread(runnable, "runtime-control");
                    thread.setDaemon(true);
                    return thread;
                }));
                server.start();
                System.out.println("Runtime control listening on http://127.0.0.1:" + controlPort);
            } catch (IOException exception) {
                server = null;
                System.err.println("Runtime control failed to start on " + controlPort + ": " + exception.getMessage());
            }
        }
        if (panelServer == null && controlPort != 18080) {
            try {
                panelServer = HttpServer.create(new InetSocketAddress(HOST, 18080), 0);
                registerContexts(panelServer);
                panelServer.setExecutor(Executors.newFixedThreadPool(4, runnable -> {
                    Thread thread = new Thread(runnable, "nso-web-panel");
                    thread.setDaemon(true);
                    return thread;
                }));
                panelServer.start();
                System.out.println("NSO Web Admin Panel listening on http://0.0.0.0:18080");
            } catch (IOException ignored) {
                panelServer = null;
                System.err.println("NSO Web Admin Panel: cong 18080 dang bi chiem (" + ignored.getMessage() + "), dung tam http://<IP>:" + controlPort);
            }
        }
    }

    private static void registerContexts(HttpServer srv) {
        srv.createContext("/api/control/health", RuntimeControlServer::handleHealth);
        srv.createContext(BROADCAST_PATH, RuntimeControlServer::handleBroadcast);
        srv.createContext(WORLD_BOSS_TEST_PATH, RuntimeControlServer::handleWorldBossTest);
        srv.createContext(SHINWA_SYNC_PATH, RuntimeControlServer::handleShinwaSync);
        srv.createContext(BOTS_LIST_PATH, RuntimeControlServer::handleBotsList);
        srv.createContext(BOT_START_PATH, RuntimeControlServer::handleBotStart);
        srv.createContext(BOT_STOP_PATH, RuntimeControlServer::handleBotStop);
        srv.createContext(BOT_ADD_PATH, RuntimeControlServer::handleBotAdd);
        srv.createContext(BOT_REMOVE_PATH, RuntimeControlServer::handleBotRemove);
        srv.createContext(BOT_START_ALL_PATH, RuntimeControlServer::handleBotStartAll);
        srv.createContext("/api/panel", RuntimeControlServer::handleNroPanelApi);
        srv.createContext("/api/item-icon", RuntimeControlServer::handleItemIcon);
        srv.createContext("/icon/", RuntimeControlServer::handleItemIconPath);
        srv.createContext("/", RuntimeControlServer::handleStaticUi);
    }

    public static synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (panelServer != null) {
            panelServer.stop(0);
            panelServer = null;
        }
    }

    private static void handleStaticUi(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            if (path.equals("/") || path.equals("/index.html")) {
                File f = new File("admin-panel/public/index.html");
                if (!f.isFile()) {
                    f = new File("Data/panel/index.html");
                }
                if (!f.isFile()) {
                    f = new File("data/panel/index.html");
                }
                if (f.isFile()) {
                    byte[] bytes = Files.readAllBytes(f.toPath());
                    Headers h = exchange.getResponseHeaders();
                    h.set("Content-Type", "text/html; charset=utf-8");
                    h.set("Cache-Control", "no-store");
                    exchange.sendResponseHeaders(200, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                    return;
                }
            }
            respond(exchange, 404, "{\"error\":\"Not found\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleItemIconPath(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String numStr = path.replaceFirst("^/icon/", "").replaceAll("[^0-9]", "");
            int iconId = numStr.isEmpty() ? 0 : Integer.parseInt(numStr);
            serveSmallIcon(exchange, iconId);
        } catch (Exception e) {
            respond(exchange, 404, "{\"error\":\"Icon not found\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleItemIcon(HttpExchange exchange) throws IOException {
        try {
            java.util.Map<String, String> q = parseQuery(exchange.getRequestURI().getRawQuery());
            int iconId = -1;
            if (q.containsKey("icon")) {
                iconId = intVal(q.get("icon"), -1);
            } else if (q.containsKey("itemId")) {
                ItemTemplate tmpl = ItemManager.getInstance().getItemTemplate(intVal(q.get("itemId"), -1));
                if (tmpl != null) iconId = tmpl.icon;
            }
            serveSmallIcon(exchange, iconId);
        } catch (Exception e) {
            respond(exchange, 404, "{\"error\":\"Icon not found\"}");
        } finally {
            exchange.close();
        }
    }

    private static void serveSmallIcon(HttpExchange exchange, int iconId) throws IOException {
        byte[] data = null;
        for (int z : new int[]{2, 3, 4, 1}) {
            data = GameData.getInstance().loadFile("Data/Img/Small/" + z + "/Small" + iconId + ".png");
            if (data != null && data.length > 0) break;
        }
        if (data == null || data.length == 0) {
            data = GameData.getInstance().loadFile("Data/Img/Small/2/Small0.png");
        }
        if (data == null) data = new byte[0];
        Headers h = exchange.getResponseHeaders();
        h.set("Content-Type", "image/png");
        h.set("Cache-Control", "public, max-age=3600");
        exchange.sendResponseHeaders(200, data.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(data);
        }
    }

    @SuppressWarnings("unchecked")
    private static void handleNroPanelApi(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String route = path.replaceFirst("^/api/panel/?", "");
            java.util.Map<String, String> q = parseQuery(exchange.getRequestURI().getRawQuery());
            if (route.isEmpty()) {
                route = q.getOrDefault("r", "stats");
            }
            JSONObject body = new JSONObject();
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                byte[] raw = readBody(exchange.getRequestBody());
                if (raw.length > 0) {
                    Object parsed = new JSONParser().parse(new String(raw, StandardCharsets.UTF_8));
                    if (parsed instanceof JSONObject jo) {
                        body = jo;
                    }
                }
            }
            Object result = dispatchPanelRoute(route, q, body);
            respond(exchange, 200, GSON.toJson(result));
        } catch (Exception e) {
            e.printStackTrace();
            java.util.Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", e.getMessage() != null ? e.getMessage() : "Lỗi xử lý yêu cầu");
            respond(exchange, 400, GSON.toJson(err));
        } finally {
            exchange.close();
        }
    }

    private static Object dispatchPanelRoute(String route, java.util.Map<String, String> q, JSONObject b) throws Exception {
        return switch (route) {
            case "stats" -> buildStats();
            case "tasks" -> buildTasksList();
            case "maps" -> buildMapsList();
            case "players" -> buildPlayersList(q);
            case "player" -> buildPlayerDetail(intVal(q.get("id"), intVal(b.get("id"), 0)));
            case "player/money" -> handlePlayerMoney(b);
            case "player/task" -> handlePlayerTask(b);
            case "player/stats" -> handlePlayerStats(b);
            case "player/give" -> handlePlayerGive(b);
            case "player/giveset" -> handlePlayerGiveSet(b);
            case "player/removeitem" -> handlePlayerRemoveItem(b);
            case "player/teleport" -> handlePlayerTeleport(b);
            case "player/kick" -> handlePlayerKick(b);
            case "player/rename" -> handlePlayerRename(b);
            case "player/delete" -> handlePlayerDelete(b);
            case "bots" -> buildBotsDashboard();
            case "bot/create" -> handleBotCreate(b);
            case "bot/toggle" -> handleBotToggle(b);
            case "bot/job" -> handleBotJob(b);
            case "bot/look" -> handleBotLook(b);
            case "bot/delete" -> handleBotDelete(b);
            case "bot/all" -> handleBotAll(b);
            case "bot/deleteall" -> handleBotDeleteAll();
            case "items" -> buildItemsList(q);
            case "accounts" -> buildAccountsList(q);
            case "account/save" -> handleAccountSave(b);
            case "account/delete" -> handleAccountDelete(b);
            case "giftcodes" -> buildGiftcodesList();
            case "giftcode/save" -> handleGiftcodeSave(b);
            case "giftcode/delete" -> handleGiftcodeDelete(b);
            case "notify" -> handleNotify(b);
            case "giftall" -> handleGiftAll(b);
            case "saveall" -> {
                Server.saveAll();
                yield java.util.Map.of("ok", true, "note", "Đã lưu dữ liệu toàn bộ người chơi đang online!");
            }
            default -> throw new IllegalArgumentException("Chưa hỗ trợ API: " + route);
        };
    }

    private static java.util.Map<String, Object> buildStats() {
        java.util.Map<String, Object> res = new LinkedHashMap<>();
        List<Char> liveChars = ServerManager.getChars();
        int realOnline = 0;
        int botsOnline = 0;
        List<java.util.Map<String, Object>> onlineList = new ArrayList<>();
        for (Char c : liveChars) {
            if (c == null || c.isCleaned) continue;
            if (c.isBot) {
                botsOnline++;
            } else {
                realOnline++;
            }
            if (onlineList.size() < 25) {
                java.util.Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", c.id);
                row.put("name", c.name);
                row.put("level", c.level);
                row.put("classId", c.classId);
                row.put("isBot", c.isBot);
                row.put("mapId", c.mapId);
                row.put("mapName", (c.zone != null && c.zone.tilemap != null) ? c.zone.tilemap.name : ("Map #" + c.mapId));
                row.put("xu", c.coin);
                row.put("yen", c.yen);
                onlineList.add(row);
            }
        }
        int totalAccounts = 0;
        int totalPlayers = 0;
        int totalBots = BotPlayerManager.getInstance().getBotStatuses().size();
        List<java.util.Map<String, Object>> topPlayers = new ArrayList<>();
        try (Connection conn = DbManager.getInstance().getConnection()) {
            try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
                if (rs.next()) totalAccounts = rs.getInt(1);
            }
            try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM players")) {
                if (rs.next()) totalPlayers = rs.getInt(1);
            }
            try (PreparedStatement ps = conn.prepareStatement("SELECT id, name, gender, class, xu, yen, taskId, CAST(JSON_EXTRACT(data, '$.exp') AS UNSIGNED) AS exp_val FROM players ORDER BY exp_val DESC LIMIT 10");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    java.util.Map<String, Object> r = new LinkedHashMap<>();
                    int pid = rs.getInt("id");
                    long exp = rs.getLong("exp_val");
                    Char live = ServerManager.findCharById(pid);
                    r.put("id", pid);
                    r.put("name", live != null ? live.name : rs.getString("name"));
                    r.put("level", live != null ? live.level : NinjaUtils.getLevel(exp));
                    r.put("classId", live != null ? live.classId : rs.getInt("class"));
                    r.put("exp", live != null ? live.exp : exp);
                    r.put("online", live != null);
                    topPlayers.add(r);
                }
            }
        } catch (Exception ignored) {
        }
        Runtime rt = Runtime.getRuntime();
        long memUsed = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long memMax = rt.maxMemory() / (1024 * 1024);
        res.put("ok", true);
        res.put("server", "Ninja School Offline");
        res.put("online", realOnline + botsOnline);
        res.put("realOnline", realOnline);
        res.put("botsOnline", botsOnline);
        res.put("totalBots", totalBots);
        res.put("accounts", totalAccounts);
        res.put("players", totalPlayers);
        res.put("memUsedMb", memUsed);
        res.put("memMaxMb", memMax);
        res.put("threads", Thread.activeCount());
        res.put("uptimeSec", (System.currentTimeMillis() - STARTED_AT) / 1000);
        res.put("expRate", Server.exp_server.isEmpty() ? 1 : Server.exp_server.get(0));
        res.put("onlineList", onlineList);
        res.put("topPlayers", topPlayers);
        return res;
    }

    private static java.util.Map<String, Object> buildTasksList() {
        List<java.util.Map<String, Object>> list = new ArrayList<>();
        if (Task.arrTaskTemplate != null && !Task.arrTaskTemplate.isEmpty()) {
            for (TaskTemplate t : Task.arrTaskTemplate) {
                java.util.Map<String, Object> m = new LinkedHashMap<>();
                int tid = t.getTaskId();
                m.put("taskId", tid);
                m.put("id", tid);
                m.put("name", t.getName());
                m.put("detail", t.getDetail());
                List<java.util.Map<String, Object>> subs = new ArrayList<>();
                if (t.getSubNames() != null) {
                    for (int sIdx = 0; sIdx < t.getSubNames().length; sIdx++) {
                        java.util.Map<String, Object> subMap = new LinkedHashMap<>();
                        subMap.put("index", sIdx);
                        subMap.put("name", t.getSubNames()[sIdx]);
                        int maxC = 1;
                        if (t.getCounts() != null && sIdx < t.getCounts().length) {
                            maxC = t.getCounts()[sIdx];
                        }
                        subMap.put("maxCount", maxC);
                        subs.add(subMap);
                    }
                }
                m.put("subs", subs);
                list.add(m);
            }
        }
        if (list.isEmpty()) {
            try (Connection conn = DbManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT taskId, name, detail, subNames, counts FROM task_template ORDER BY taskId");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int tid = rs.getInt("taskId");
                    java.util.Map<String, Object> m = new LinkedHashMap<>();
                    m.put("taskId", tid);
                    m.put("id", tid);
                    m.put("name", rs.getString("name"));
                    m.put("detail", rs.getString("detail"));
                    List<java.util.Map<String, Object>> subs = new ArrayList<>();
                    JSONArray subNames = parseJsonArr(rs.getString("subNames"));
                    JSONArray counts = parseJsonArr(rs.getString("counts"));
                    if (subNames != null) {
                        for (int sIdx = 0; sIdx < subNames.size(); sIdx++) {
                            java.util.Map<String, Object> subMap = new LinkedHashMap<>();
                            subMap.put("index", sIdx);
                            subMap.put("name", String.valueOf(subNames.get(sIdx)));
                            int maxC = 1;
                            if (counts != null && sIdx < counts.size()) {
                                maxC = ((Number) counts.get(sIdx)).intValue();
                            }
                            subMap.put("maxCount", maxC);
                            subs.add(subMap);
                        }
                    }
                    m.put("subs", subs);
                    list.add(m);
                }
            } catch (Exception ignored) {
            }
        }
        return java.util.Map.of("ok", true, "tasks", list, "total", list.size());
    }

    private static java.util.Map<String, Object> buildMapsList() {
        List<java.util.Map<String, Object>> list = new ArrayList<>();
        List<TileMap> maps = MapManager.getInstance().getTileMaps();
        if (maps != null) {
            for (TileMap tm : maps) {
                java.util.Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", tm.id);
                m.put("name", tm.name);
                list.add(m);
            }
        }
        return java.util.Map.of("ok", true, "maps", list, "total", list.size());
    }

    private static java.util.Map<String, Object> buildPlayersList(java.util.Map<String, String> q) throws Exception {
        String search = q.getOrDefault("q", "").trim();
        String state = q.getOrDefault("state", "");
        String kind = q.getOrDefault("kind", "");
        int classFilter = intVal(q.get("classId"), -1);
        List<java.util.Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DbManager.getInstance().getConnection()) {
            StringBuilder sql = new StringBuilder(
                "SELECT p.id, p.user_id, p.name, p.gender, p.class, p.xu, p.yen, p.taskId, p.map, p.online, "
                + "u.username, u.luong, u.status AS user_status, "
                + "CAST(JSON_EXTRACT(p.data, '$.exp') AS UNSIGNED) AS exp_val, "
                + "EXISTS(SELECT 1 FROM panel_bots b WHERE b.char_id = p.id) AS is_bot "
                + "FROM players p LEFT JOIN users u ON u.id = p.user_id WHERE 1=1 ");
            List<Object> params = new ArrayList<>();
            if (!search.isEmpty()) {
                sql.append("AND (p.name LIKE ? OR u.username LIKE ? OR p.id = ?) ");
                params.add("%" + search + "%");
                params.add("%" + search + "%");
                params.add(intVal(search, -999));
            }
            if (classFilter >= 0) {
                sql.append("AND p.class = ? ");
                params.add(classFilter);
            }
            if ("bot".equals(kind)) {
                sql.append("AND (p.user_id = 0 OR EXISTS(SELECT 1 FROM panel_bots b WHERE b.char_id = p.id)) ");
            } else if ("human".equals(kind)) {
                sql.append("AND p.user_id > 0 AND NOT EXISTS(SELECT 1 FROM panel_bots b WHERE b.char_id = p.id) ");
            }
            sql.append("ORDER BY p.id DESC LIMIT 200");
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int pid = rs.getInt("id");
                        Char live = ServerManager.findCharById(pid);
                        boolean isOnline = live != null;
                        if ("online".equals(state) && !isOnline) continue;
                        if ("offline".equals(state) && isOnline) continue;

                        long exp = live != null ? live.exp : rs.getLong("exp_val");
                        int lv = live != null ? live.level : NinjaUtils.getLevel(exp);
                        int mapId = live != null ? live.mapId : parseMapId(rs.getString("map"));
                        Map mapObj = MapManager.getInstance().find(mapId);
                        String mapName = (mapObj != null && mapObj.tilemap != null) ? mapObj.tilemap.name : ("Map #" + mapId);
                        int taskId = live != null ? live.taskId : rs.getInt("taskId");

                        java.util.Map<String, Object> r = new LinkedHashMap<>();
                        r.put("id", pid);
                        r.put("userId", rs.getInt("user_id"));
                        r.put("name", live != null ? live.name : rs.getString("name"));
                        r.put("username", rs.getString("username") != null ? rs.getString("username") : (rs.getInt("user_id") == 0 ? "bot" : ""));
                        r.put("gender", live != null ? live.gender : rs.getInt("gender"));
                        r.put("classId", live != null ? live.classId : rs.getInt("class"));
                        r.put("level", lv);
                        r.put("exp", exp);
                        r.put("xu", live != null ? live.coin : rs.getLong("xu"));
                        r.put("yen", live != null ? live.yen : rs.getLong("yen"));
                        r.put("luong", (live != null && live.user != null) ? live.user.gold : rs.getLong("luong"));
                        r.put("taskId", taskId);
                        r.put("taskName", getTaskName(taskId));
                        r.put("mapId", mapId);
                        r.put("mapName", mapName);
                        r.put("online", isOnline);
                        r.put("isBot", (live != null && live.isBot) || rs.getBoolean("is_bot") || rs.getInt("user_id") == 0);
                        rows.add(r);
                    }
                }
            }
        }
        return java.util.Map.of("ok", true, "rows", rows, "total", rows.size());
    }

    private static java.util.Map<String, Object> buildPlayerDetail(int playerId) throws Exception {
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                 "SELECT p.*, u.username, u.luong, u.status AS user_status, u.role AS user_role, u.tongnap AS user_tongnap "
                 + "FROM players p LEFT JOIN users u ON u.id = p.user_id WHERE p.id = ? LIMIT 1")) {
            ps.setInt(1, playerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Không tìm thấy nhân vật #" + playerId);
                }
                Char live = ServerManager.findCharById(playerId);
                boolean online = live != null;
                JSONObject dataObj = parseJsonObj(rs.getString("data"));
                long exp = online ? live.exp : longVal(dataObj.get("exp"), 0L);
                int lv = online ? live.level : NinjaUtils.getLevel(exp);
                int mapId = online ? live.mapId : parseMapId(rs.getString("map"));
                Map mapObj = MapManager.getInstance().find(mapId);
                String mapName = (mapObj != null && mapObj.tilemap != null) ? mapObj.tilemap.name : ("Map #" + mapId);

                int taskId = online ? live.taskId : rs.getInt("taskId");
                int taskIndex = 0;
                int taskCount = 0;
                if (online && live.taskMain != null) {
                    taskIndex = live.taskMain.index;
                    taskCount = live.taskMain.count;
                } else {
                    JSONObject tObj = parseJsonObj(rs.getString("task"));
                    taskIndex = intVal(tObj.get("index"), 0);
                    taskCount = intVal(tObj.get("count"), 0);
                }

                int[] pot = new int[]{15, 5, 5, 5};
                if (online) {
                    pot = live.potential;
                } else {
                    JSONArray pArr = parseJsonArr(rs.getString("potential"));
                    for (int i = 0; i < Math.min(4, pArr.size()); i++) {
                        pot[i] = intVal(pArr.get(i), 5);
                    }
                }

                java.util.Map<String, Object> p = new LinkedHashMap<>();
                p.put("id", playerId);
                p.put("userId", rs.getInt("user_id"));
                p.put("name", online ? live.name : rs.getString("name"));
                p.put("username", rs.getString("username") != null ? rs.getString("username") : "bot");
                p.put("online", online);
                p.put("isBot", (online && live.isBot) || rs.getInt("user_id") == 0);
                p.put("gender", online ? live.gender : rs.getInt("gender"));
                int classId = online ? live.classId : rs.getInt("class");
                p.put("classId", classId);
                p.put("className", getClassName(classId));
                p.put("x", online ? live.x : 228);
                p.put("y", online ? live.y : 192);
                p.put("level", lv);
                p.put("exp", exp);
                p.put("xu", online ? live.coin : rs.getLong("xu"));
                p.put("xuInBox", online ? live.coinInBox : rs.getLong("xuInBox"));
                p.put("yen", online ? live.yen : rs.getLong("yen"));
                p.put("luong", (online && live.user != null) ? live.user.gold : rs.getLong("luong"));
                p.put("tongnap", rs.getLong("user_tongnap"));
                p.put("point", online ? live.potentialPoint : rs.getInt("point"));
                p.put("spoint", online ? live.skillPoint : rs.getInt("spoint"));
                p.put("pot0", pot[0]);
                p.put("pot1", pot[1]);
                p.put("pot2", pot[2]);
                p.put("pot3", pot[3]);
                p.put("potential", List.of(pot[0], pot[1], pot[2], pot[3]));
                p.put("bagCount", online ? live.numberCellBag : rs.getInt("numberCellBag"));
                p.put("boxCount", online ? live.numberCellBox : rs.getInt("numberCellBox"));
                p.put("numberCellBag", online ? live.numberCellBag : rs.getInt("numberCellBag"));
                p.put("numberCellBox", online ? live.numberCellBox : rs.getInt("numberCellBox"));
                p.put("mapId", mapId);
                p.put("mapName", mapName);
                p.put("userStatus", rs.getInt("user_status"));
                p.put("userRole", rs.getInt("user_role"));
                p.put("task", java.util.Map.of("id", taskId, "index", taskIndex, "count", taskCount, "name", getTaskName(taskId)));

                List<java.util.Map<String, Object>> skillsList = new ArrayList<>();
                if (online && live.vSkill != null) {
                    for (Skill sk : live.vSkill) {
                        if (sk == null || sk.template == null) continue;
                        java.util.Map<String, Object> sm = new LinkedHashMap<>();
                        sm.put("id", sk.template.id);
                        sm.put("name", sk.template.name);
                        sm.put("point", sk.point);
                        sm.put("maxPoint", sk.template.maxPoint);
                        sm.put("level", sk.level);
                        sm.put("type", sk.template.type);
                        sm.put("icon", sk.template.iconId);
                        skillsList.add(sm);
                    }
                } else {
                    JSONArray skArr = parseJsonArr(rs.getString("skill"));
                    for (Object o : skArr) {
                        if (o instanceof JSONObject so) {
                            int sid = intVal(so.get("id"), -1);
                            int spt = intVal(so.get("point"), 0);
                            Skill skObj = GameData.getInstance().getSkill(classId, sid, Math.max(1, spt));
                            java.util.Map<String, Object> sm = new LinkedHashMap<>();
                            sm.put("id", sid);
                            sm.put("name", (skObj != null && skObj.template != null) ? skObj.template.name : ("Kỹ năng #" + sid));
                            sm.put("point", spt);
                            sm.put("maxPoint", (skObj != null && skObj.template != null) ? skObj.template.maxPoint : 10);
                            sm.put("level", skObj != null ? skObj.level : 0);
                            sm.put("type", (skObj != null && skObj.template != null) ? skObj.template.type : 1);
                            sm.put("icon", (skObj != null && skObj.template != null) ? skObj.template.iconId : 0);
                            skillsList.add(sm);
                        }
                    }
                }
                p.put("skills", skillsList);

                if (online) {
                    p.put("equiped", serializeLiveItems(live.equipment));
                    p.put("fashion", serializeLiveItems(live.fashion));
                    p.put("mount", serializeLiveItems(live.mount));
                    p.put("bag", serializeLiveItems(live.bag));
                    p.put("box", serializeLiveItems(live.box));
                } else {
                    p.put("equiped", serializeJsonItems(rs.getString("equiped")));
                    p.put("fashion", serializeJsonItems(rs.getString("fashion")));
                    p.put("mount", serializeJsonItems(rs.getString("mount")));
                    p.put("bag", serializeJsonItems(rs.getString("bag")));
                    p.put("box", serializeJsonItems(rs.getString("box")));
                }
                return p;
            }
        }
    }

    private static List<java.util.Map<String, Object>> serializeLiveItems(Item[] arr) {
        List<java.util.Map<String, Object>> list = new ArrayList<>();
        if (arr == null) return list;
        for (int i = 0; i < arr.length; i++) {
            Item it = arr[i];
            if (it == null) continue;
            java.util.Map<String, Object> m = new LinkedHashMap<>();
            m.put("slot", i);
            m.put("id", it.id);
            m.put("name", it.template != null ? it.template.name : ("Item #" + it.id));
            m.put("icon", it.template != null ? it.template.icon : 0);
            m.put("qty", it.getQuantity());
            m.put("upgrade", it.upgrade);
            m.put("sys", it.sys);
            list.add(m);
        }
        return list;
    }

    private static List<java.util.Map<String, Object>> serializeJsonItems(String raw) {
        List<java.util.Map<String, Object>> list = new ArrayList<>();
        JSONArray arr = parseJsonArr(raw);
        for (int i = 0; i < arr.size(); i++) {
            Object o = arr.get(i);
            if (!(o instanceof JSONObject jo)) continue;
            int id = intVal(jo.get("id"), -1);
            if (id < 0) continue;
            ItemTemplate tmpl = ItemManager.getInstance().getItemTemplate(id);
            java.util.Map<String, Object> m = new LinkedHashMap<>();
            m.put("slot", intVal(jo.get("index"), i));
            m.put("id", id);
            m.put("name", tmpl != null ? tmpl.name : ("Item #" + id));
            m.put("icon", tmpl != null ? tmpl.icon : 0);
            m.put("qty", intVal(jo.get("quantity"), 1));
            m.put("upgrade", intVal(jo.get("upgrade"), 0));
            m.put("sys", intVal(jo.get("sys"), 0));
            list.add(m);
        }
        return list;
    }

    private static Object handlePlayerMoney(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        long xu = longVal(b.get("xu"), 0);
        long yen = longVal(b.get("yen"), 0);
        long luong = longVal(b.get("luong"), 0);
        Char live = ServerManager.findCharById(id);
        if (live != null) {
            if (xu != 0) live.addCoin(xu);
            if (yen != 0) live.addYen(yen);
            if (luong != 0 && live.user != null) live.addGold((int) luong);
            live.getService().updateInfoMe();
            return java.util.Map.of("ok", true, "note", "Đã cộng tiền trực tiếp cho " + live.name + " (Đang online)!");
        }
        try (Connection conn = DbManager.getInstance().getConnection()) {
            if (xu != 0 || yen != 0) {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE players SET xu = GREATEST(0, xu + ?), yen = GREATEST(0, yen + ?) WHERE id = ?")) {
                    ps.setLong(1, xu);
                    ps.setLong(2, yen);
                    ps.setInt(3, id);
                    ps.executeUpdate();
                }
            }
            if (luong != 0) {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET luong = GREATEST(0, luong + ?) WHERE id = (SELECT user_id FROM players WHERE id = ? LIMIT 1)")) {
                    ps.setLong(1, luong);
                    ps.setInt(2, id);
                    ps.executeUpdate();
                }
            }
        }
        return java.util.Map.of("ok", true, "note", "Đã cập nhật tiền vào Database!");
    }

    @SuppressWarnings("unchecked")
    private static Object handlePlayerTask(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        String action = strVal(b.get("action"), "set");
        int taskId = intVal(b.get("taskId"), 0);
        int index = intVal(b.get("index"), intVal(b.get("taskIndex"), 0));
        int count = intVal(b.get("count"), intVal(b.get("taskCount"), 0));

        Char live = ServerManager.findCharById(id);
        if (live != null) {
            if ("finish".equals(action)) {
                live.finishCurrentTask();
                taskId = live.taskId;
                index = live.taskMain != null ? live.taskMain.index : 0;
                count = live.taskMain != null ? live.taskMain.count : 0;
            } else {
                if ("next_step".equals(action) && live.taskMain != null) {
                    taskId = live.taskId;
                    index = live.taskMain.index + 1;
                    count = 0;
                } else if ("next_task".equals(action)) {
                    taskId = live.taskId + 1;
                    index = 0;
                    count = 0;
                }
                TaskTemplate tmpl = (Task.arrTaskTemplate != null && taskId >= 0 && taskId < Task.arrTaskTemplate.size())
                        ? Task.arrTaskTemplate.get(taskId) : null;
                int maxIdx = (tmpl != null && tmpl.getSubNames() != null) ? Math.max(0, tmpl.getSubNames().length - 1) : 0;
                if (index > maxIdx && taskId + 1 < (Task.arrTaskTemplate != null ? Task.arrTaskTemplate.size() : 43)) {
                    taskId++;
                    index = 0;
                    count = 0;
                } else {
                    index = Math.max(0, Math.min(maxIdx, index));
                }
                live.setTaskMain(taskId, index, count);
            }
            live.serverMessage("GM đã cập nhật nhiệm vụ: " + getTaskName(taskId) + " (Bước " + index + ")");
        } else {
            TaskTemplate tmpl = (Task.arrTaskTemplate != null && taskId >= 0 && taskId < Task.arrTaskTemplate.size())
                    ? Task.arrTaskTemplate.get(taskId) : null;
            int maxIdx = (tmpl != null && tmpl.getSubNames() != null) ? Math.max(0, tmpl.getSubNames().length - 1) : 0;
            if ("next_step".equals(action)) {
                index++;
                count = 0;
                if (index > maxIdx) {
                    taskId++;
                    index = 0;
                }
            } else if ("next_task".equals(action) || "finish".equals(action)) {
                taskId++;
                index = 0;
                count = 0;
            }
        }
        JSONObject taskJson = new JSONObject();
        taskJson.put("id", taskId);
        taskJson.put("index", index);
        taskJson.put("count", count);
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE players SET taskId = ?, task = ? WHERE id = ?")) {
            ps.setInt(1, taskId);
            ps.setString(2, taskJson.toJSONString());
            ps.setInt(3, id);
            ps.executeUpdate();
        }
        return java.util.Map.of("ok", true, "taskId", taskId, "index", index, "count", count, "note", "Đã cập nhật nhiệm vụ: " + getTaskName(taskId));
    }

    @SuppressWarnings("unchecked")
    private static int learnOfflineSkills(int playerId) {
        int learned = 0;
        try (Connection conn = DbManager.getInstance().getConnection()) {
            int classId = 0;
            long exp = 0;
            int level = 1;
            String rawSkills = "[]";
            try (PreparedStatement ps = conn.prepareStatement("SELECT class, data, skill FROM players WHERE id = ?")) {
                ps.setInt(1, playerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return 0;
                    classId = rs.getInt("class");
                    rawSkills = rs.getString("skill");
                    JSONObject dataObj = parseJsonObj(rs.getString("data"));
                    exp = longVal(dataObj.get("exp"), 0L);
                    level = NinjaUtils.getLevel(exp);
                }
            }
            if (classId <= 0) return 0;
            Clazz n = GameData.getInstance().findClass((byte) classId);
            if (n == null || n.getSkillTemplates() == null) return 0;

            JSONArray skArr = parseJsonArr(rawSkills);
            Set<Integer> existingIds = new HashSet<>();
            for (Object o : skArr) {
                if (o instanceof JSONObject jo) {
                    existingIds.add(intVal(jo.get("id"), -1));
                }
            }

            for (SkillTemplate tem : n.getSkillTemplates()) {
                if (tem == null || tem.skills == null || tem.skills.isEmpty()) continue;
                Skill skillPoint1 = null;
                for (Skill sk : tem.skills) {
                    if (sk.point == 1) {
                        skillPoint1 = sk;
                        break;
                    }
                }
                if (skillPoint1 == null && !tem.skills.isEmpty()) {
                    skillPoint1 = tem.skills.get(0);
                }
                if (skillPoint1 == null || skillPoint1.level > level) continue;

                if (!existingIds.contains(tem.id)) {
                    JSONObject jo = new JSONObject();
                    jo.put("id", tem.id);
                    jo.put("point", 1);
                    skArr.add(jo);
                    existingIds.add(tem.id);
                    learned++;
                }
            }

            try (PreparedStatement ps = conn.prepareStatement("UPDATE players SET skill = ?, spoint = GREATEST(spoint, 100) WHERE id = ?")) {
                ps.setString(1, skArr.toJSONString());
                ps.setInt(2, playerId);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return learned;
    }

    @SuppressWarnings("unchecked")
    private static void upgradeOfflineEquippedTo16(int playerId) {
        try (Connection conn = DbManager.getInstance().getConnection()) {
            String rawEq = "[]";
            try (PreparedStatement ps = conn.prepareStatement("SELECT equiped FROM players WHERE id = ?")) {
                ps.setInt(1, playerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) rawEq = rs.getString("equiped");
                }
            }
            JSONArray arr = parseJsonArr(rawEq);
            for (Object o : arr) {
                if (o instanceof JSONObject jo) {
                    jo.put("upgrade", 16);
                }
            }
            try (PreparedStatement ps = conn.prepareStatement("UPDATE players SET equiped = ? WHERE id = ?")) {
                ps.setString(1, arr.toJSONString());
                ps.setInt(2, playerId);
                ps.executeUpdate();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static int calculateTotalPotentialForLevel(int level) {
        if (level <= 1) return 0;
        int pot = level * 10;
        if (level >= 70) pot += (level - 70) * 10;
        if (level >= 80) pot += (level - 80) * 10;
        if (level >= 90) pot += (level - 90) * 10;
        if (level >= 100) pot += (level - 100) * 10;
        if (level >= 130) pot += (level - 130) * 10;
        if (level >= 145) pot += (level - 145) * 10;
        return pot;
    }

    public static int calculateTotalSkillPointForLevel(int level, int classId) {
        if (classId <= 0 || level < 10) return 0;
        return level - 9;
    }

    @SuppressWarnings("unchecked")
    private static Object handlePlayerStats(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        String special = strVal(b.get("special"), "");
        Char live = ServerManager.findCharById(id);

        boolean learnSkills = Boolean.TRUE.equals(b.get("learnSkills")) || "learn_skills".equals(special);
        boolean up16 = Boolean.TRUE.equals(b.get("up16")) || "up_16".equals(special);

        if (learnSkills) {
            if (live != null) {
                int learned = AdminService.getInstance().learnAllClassSkills(live);
                return java.util.Map.of("ok", true, "learned", learned, "note", "Đã mở khóa toàn bộ kỹ năng thỏa mãn cấp độ " + live.level + " cho " + live.name + "!");
            } else {
                int learned = learnOfflineSkills(id);
                return java.util.Map.of("ok", true, "learned", learned, "note", "Đã mở khóa toàn bộ kỹ năng môn phái theo cấp độ vào Database (Offline)!");
            }
        }
        if (up16) {
            if (live != null) {
                AdminService.getInstance().upgradeAllEquippedTo16(live);
                live.saveData();
                return java.util.Map.of("ok", true, "note", "Đã đập toàn bộ trang bị đang mặc lên +16 cho " + live.name + "!");
            } else {
                upgradeOfflineEquippedTo16(id);
                return java.util.Map.of("ok", true, "note", "Đã đập toàn bộ trang bị đang mặc lên +16 vào Database!");
            }
        }

        int level = intVal(b.get("level"), -1);
        int classId = intVal(b.get("classId"), -1);
        int point = intVal(b.get("point"), -1);
        int spoint = intVal(b.get("spoint"), -1);
        int pot0 = intVal(b.get("pot0"), -1);
        int pot1 = intVal(b.get("pot1"), -1);
        int pot2 = intVal(b.get("pot2"), -1);
        int pot3 = intVal(b.get("pot3"), -1);
        int bagCells = Math.max(30, Math.min(120, intVal(b.get("numberCellBag"), intVal(b.get("bagCount"), 30))));
        int boxCells = Math.max(30, Math.min(120, intVal(b.get("numberCellBox"), intVal(b.get("boxCount"), 30))));
        long exp = (level >= 1 && level <= 130) ? NinjaUtils.getExpFromLevel(level) : -1;

        if (live != null) {
            boolean levelChanged = (level >= 1 && level <= 130 && level != live.level);
            if (classId >= 0 && classId <= 6) live.classId = (byte) classId;
            if (level >= 1 && level <= 130) {
                live.level = (short) level;
                live.exp = exp;
                live.expDown = 0;
            }
            if (pot0 >= 0) live.potential[0] = (short) Math.max(1, pot0);
            if (pot1 >= 0) live.potential[1] = (short) Math.max(1, pot1);
            if (pot2 >= 0) live.potential[2] = (short) Math.max(1, pot2);
            if (pot3 >= 0) live.potential[3] = (short) Math.max(1, pot3);

            // Tự động tính toán điểm tiềm năng dư chuẩn theo cấp độ nếu không truyền point cụ thể
            int sumAllocated = Math.max(0, (live.potential[0] + live.potential[1] + live.potential[2] + live.potential[3]) - 25);
            int totalPotForLevel = calculateTotalPotentialForLevel(live.level);
            if (point >= 0) {
                live.potentialPoint = (short) point;
            } else {
                live.potentialPoint = (short) Math.max(0, totalPotForLevel - sumAllocated);
            }

            // Tự động tính toán điểm kỹ năng dư chuẩn theo cấp độ nếu không truyền spoint cụ thể
            int usedSkillPoints = 0;
            if (live.vSkill != null) {
                for (Skill s : live.vSkill) {
                    if (s != null && s.point > 1) {
                        usedSkillPoints += (s.point - 1);
                    }
                }
            }
            int totalSkillForLevel = calculateTotalSkillPointForLevel(live.level, live.classId);
            if (spoint >= 0) {
                live.skillPoint = (short) spoint;
            } else {
                live.skillPoint = (short) Math.max(0, totalSkillForLevel - usedSkillPoints);
            }

            if (bagCells > live.bag.length) {
                Item[] nb = new Item[bagCells];
                System.arraycopy(live.bag, 0, nb, 0, live.bag.length);
                live.bag = nb;
            }
            live.numberCellBag = (byte) bagCells;
            live.numberCellBox = (byte) boxCells;
            live.setAbility();
            live.hp = live.maxHP;
            live.mp = live.maxMP;
            live.getService().updatePotential();
            live.getService().loadSkill();
            live.getService().updateInfoMe();
            if (levelChanged) {
                live.getService().levelUp();
                if (live.zone != null && live.zone.getService() != null) {
                    live.zone.getService().loadLevel(live);
                }
            }
            live.saveData();
            return java.util.Map.of("ok", true, "note", "Đã lưu Lv." + live.level + " (+Tiềm năng dư: " + live.potentialPoint + ", Kỹ năng dư: " + live.skillPoint + ") cho " + live.name + "!");
        }

        try (Connection conn = DbManager.getInstance().getConnection()) {
            JSONObject dataObj = new JSONObject();
            int curClass = 0, curPoint = 0, curSpoint = 0, curLevel = 1;
            String rawSkills = "[]";
            int[] curPot = new int[]{15, 5, 5, 5};
            try (PreparedStatement ps = conn.prepareStatement("SELECT class, point, spoint, potential, skill, data FROM players WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        curClass = rs.getInt("class");
                        curPoint = rs.getInt("point");
                        curSpoint = rs.getInt("spoint");
                        rawSkills = rs.getString("skill");
                        JSONArray pArr = parseJsonArr(rs.getString("potential"));
                        for (int i = 0; i < Math.min(4, pArr.size()); i++) {
                            curPot[i] = intVal(pArr.get(i), 5);
                        }
                        dataObj = parseJsonObj(rs.getString("data"));
                        long dbExp = longVal(dataObj.get("exp"), 0L);
                        curLevel = NinjaUtils.getLevel(dbExp);
                    }
                }
            }
            if (exp >= 0) {
                dataObj.put("exp", exp);
                dataObj.put("expDown", 0);
            }
            int finalLevel = (level >= 1 && level <= 130) ? level : curLevel;
            int finalClass = (classId >= 0 && classId <= 6) ? classId : curClass;
            int fPot0 = (pot0 >= 0) ? pot0 : curPot[0];
            int fPot1 = (pot1 >= 0) ? pot1 : curPot[1];
            int fPot2 = (pot2 >= 0) ? pot2 : curPot[2];
            int fPot3 = (pot3 >= 0) ? pot3 : curPot[3];
            String potJson = "[" + fPot0 + "," + fPot1 + "," + fPot2 + "," + fPot3 + "]";

            int sumAllocated = Math.max(0, (fPot0 + fPot1 + fPot2 + fPot3) - 25);
            int totalPotForLevel = calculateTotalPotentialForLevel(finalLevel);
            int finalPoint = (point >= 0) ? point : Math.max(0, totalPotForLevel - sumAllocated);

            int usedSkillPoints = 0;
            try {
                JSONArray skArr = parseJsonArr(rawSkills);
                for (Object o : skArr) {
                    if (o instanceof JSONObject jo) {
                        int skPoint = intVal(jo.get("point"), 1);
                        if (skPoint > 1) usedSkillPoints += (skPoint - 1);
                    }
                }
            } catch (Exception ignored) {}
            int totalSkillForLevel = calculateTotalSkillPointForLevel(finalLevel, finalClass);
            int finalSpoint = (spoint >= 0) ? spoint : Math.max(0, totalSkillForLevel - usedSkillPoints);

            try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE players SET class = ?, point = ?, spoint = ?, potential = ?, numberCellBag = ?, numberCellBox = ?, data = ? WHERE id = ?")) {
                ps.setInt(1, finalClass);
                ps.setInt(2, finalPoint);
                ps.setInt(3, finalSpoint);
                ps.setString(4, potJson);
                ps.setInt(5, bagCells);
                ps.setInt(6, boxCells);
                ps.setString(7, dataObj.toJSONString());
                ps.setInt(8, id);
                ps.executeUpdate();
            }
            return java.util.Map.of("ok", true, "note", "Đã lưu Lv." + finalLevel + " (+Tiềm năng dư: " + finalPoint + ", Kỹ năng dư: " + finalSpoint + ") vào Database!");
        }
    }

    @SuppressWarnings("unchecked")
    private static Object handlePlayerGive(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        int itemId = intVal(b.get("itemId"), -1);
        int qty = Math.max(1, intVal(b.get("qty"), 1));
        int upgrade = Math.max(0, Math.min(16, intVal(b.get("upgrade"), 0)));
        int sys = Math.max(0, Math.min(4, intVal(b.get("sys"), 0)));
        boolean isLock = Boolean.TRUE.equals(b.get("isLock"));

        ItemTemplate tmpl = ItemManager.getInstance().getItemTemplate(itemId);
        if (tmpl == null) {
            throw new IllegalArgumentException("Không tìm thấy vật phẩm ID #" + itemId);
        }

        Item item = ItemFactory.getInstance().newItem(itemId);
        item.isLock = isLock;
        item.setQuantity(qty);
        item.sys = (byte) sys;
        item.expire = -1;
        if (tmpl.isTypeMount()) {
            Mount m = Converter.getInstance().toMount(item);
            if (m.options.size() <= 2) m.randomOptionMount();
            item.options = m.options;
            if (upgrade > 0) item.upgrade = (byte) upgrade;
        } else if (tmpl.isTypeBody() || tmpl.isTypeNgocKham()) {
            Equip eq = Converter.getInstance().toEquip(item);
            eq.randomOption();
            item.options = eq.options;
            if (upgrade > 0) item.next(upgrade);
        }

        giveItemToPlayer(id, item);
        return java.util.Map.of("ok", true, "note", "Đã gửi " + qty + "x " + tmpl.name + (upgrade > 0 ? (" (+" + upgrade + ")") : "") + "!");
    }

    private static Object handlePlayerGiveSet(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        String setKey = strVal(b.get("setKey"), "set_mounts");
        int[] itemIds;
        int upgrade = 0;
        String label;
        switch (setKey) {
            case "set_mounts" -> {
                itemIds = new int[]{830, 850, 1076, 1175, 1250, 798, 802};
                label = "Bộ Thú Cưỡi VIP (Phượng Hoàng, Bạch Hổ, Kỳ Lân, Hỏa Sư Vương...)";
            }
            case "set_anime" -> {
                itemIds = new int[]{1131, 1133, 1132, 1173, 1174, 1093, 1092};
                label = "Bộ Cải Trang Anime (Madara, Naruto, Sakura, Obito, Akatsuki)";
            }
            case "set_legend" -> {
                itemIds = new int[]{820, 542, 541, 594, 796, 795, 805, 806, 815};
                label = "Bộ Cải Trang Truyền Thuyết & Thời Trang";
            }
            case "set_pets" -> {
                itemIds = new int[]{851, 1172, 847, 828, 797, 799, 800};
                label = "Bộ Thú Nuôi & Pháp Khí (Ứng Long, Thanh Long, Hakairo Yoroi...)";
            }
            default -> {
                itemIds = new int[]{ItemName.THAI_DUONG_VO_CUC_KIEM, ItemName.THAI_DUONG_THIEN_HOA_TIEU, ItemName.THAI_DUONG_TANG_HON_DAO, ItemName.THAI_DUONG_BANG_THAN_CUNG, ItemName.THAI_DUONG_CHIEN_LUC_DAO, ItemName.THAI_DUONG_HOANG_PHONG_PHIEN};
                upgrade = 16;
                label = "Bộ Vũ Khí Thái Dương 9x (+16)";
            }
        }
        for (int iid : itemIds) {
            Item item = ItemFactory.getInstance().newItem9X(iid, true);
            if (item == null || item.template == null) {
                item = ItemFactory.getInstance().newItem(iid);
            }
            item.isLock = false;
            item.expire = -1;
            if (item.template.isTypeMount()) {
                Mount m = Converter.getInstance().toMount(item);
                m.randomOptionMount();
                item.options = m.options;
                item.upgrade = 99;
                item.sys = 4;
            } else {
                Equip eq = Converter.getInstance().toEquip(item);
                eq.randomOption();
                if (!eq.options.isEmpty()) item.options = eq.options;
                if (upgrade > 0) item.next(upgrade);
            }
            giveItemToPlayer(id, item);
        }
        return java.util.Map.of("ok", true, "note", "Đã gửi thành công: " + label);
    }

    @SuppressWarnings("unchecked")
    private static void giveItemToPlayer(int playerId, Item item) throws Exception {
        Char live = ServerManager.findCharById(playerId);
        if (live != null) {
            if (live.getSlotNull() <= 0) {
                Item[] nb = new Item[Math.min(120, live.bag.length + 30)];
                System.arraycopy(live.bag, 0, nb, 0, live.bag.length);
                live.bag = nb;
                live.numberCellBag = (byte) nb.length;
            }
            live.addItemToBag(item);
            return;
        }
        try (Connection conn = DbManager.getInstance().getConnection()) {
            JSONArray bagArr = new JSONArray();
            int bagCells = 60;
            try (PreparedStatement ps = conn.prepareStatement("SELECT bag, numberCellBag FROM players WHERE id = ?")) {
                ps.setInt(1, playerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        bagArr = parseJsonArr(rs.getString("bag"));
                        bagCells = Math.max(60, rs.getInt("numberCellBag"));
                    }
                }
            }
            HashSet<Integer> usedIdx = new HashSet<>();
            for (Object o : bagArr) {
                if (o instanceof JSONObject jo) usedIdx.add(intVal(jo.get("index"), 0));
            }
            int nextIdx = 0;
            while (usedIdx.contains(nextIdx)) nextIdx++;
            item.index = nextIdx;
            bagArr.add(item.toJSONObject());
            bagCells = Math.max(bagCells, nextIdx + 5);
            try (PreparedStatement ps = conn.prepareStatement("UPDATE players SET bag = ?, numberCellBag = ? WHERE id = ?")) {
                ps.setString(1, bagArr.toJSONString());
                ps.setInt(2, bagCells);
                ps.setInt(3, playerId);
                ps.executeUpdate();
            }
        }
    }

    private static Object handlePlayerRemoveItem(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        String where = strVal(b.get("where"), "bag");
        int slot = intVal(b.get("slot"), -1);
        Char live = ServerManager.findCharById(id);
        if (live != null) {
            Item[] target = switch (where) {
                case "equiped" -> live.equipment;
                case "fashion" -> live.fashion;
                case "mount" -> live.mount;
                case "box" -> live.box;
                default -> live.bag;
            };
            if (target != null && slot >= 0 && slot < target.length) {
                target[slot] = null;
                live.setAbility();
                live.setFashion();
                live.getService().updateInfoMe();
            }
            return java.util.Map.of("ok", true, "note", "Đã xóa vật phẩm khỏi " + where);
        }
        String col = switch (where) {
            case "equiped" -> "equiped";
            case "fashion" -> "fashion";
            case "mount" -> "mount";
            case "box" -> "box";
            default -> "bag";
        };
        try (Connection conn = DbManager.getInstance().getConnection()) {
            JSONArray arr = new JSONArray();
            try (PreparedStatement ps = conn.prepareStatement("SELECT `" + col + "` FROM players WHERE id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) arr = parseJsonArr(rs.getString(1));
                }
            }
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.size(); i++) {
                Object o = arr.get(i);
                if (o instanceof JSONObject jo && intVal(jo.get("index"), i) == slot) continue;
                next.add(o);
            }
            try (PreparedStatement ps = conn.prepareStatement("UPDATE players SET `" + col + "` = ? WHERE id = ?")) {
                ps.setString(1, next.toJSONString());
                ps.setInt(2, id);
                ps.executeUpdate();
            }
        }
        return java.util.Map.of("ok", true, "note", "Đã xóa vật phẩm!");
    }

    private static Object handlePlayerTeleport(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        int mapId = intVal(b.get("mapId"), 22);
        Char live = ServerManager.findCharById(id);
        if (live != null) {
            AdminService.getInstance().teleportToMap(live, mapId);
            return java.util.Map.of("ok", true, "note", "Đã dịch chuyển " + live.name + " tới Map #" + mapId);
        }
        short[] xy = NinjaUtils.getXY(mapId);
        String mapJson = "[" + mapId + "," + (xy != null ? xy[0] : 500) + "," + (xy != null ? xy[1] : 264) + "]";
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE players SET map = ? WHERE id = ?")) {
            ps.setString(1, mapJson);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
        return java.util.Map.of("ok", true, "note", "Đã cập nhật vị trí Map #" + mapId);
    }

    private static Object handlePlayerKick(JSONObject b) {
        int id = intVal(b.get("id"), 0);
        Char live = ServerManager.findCharById(id);
        if (live != null) {
            if (live.isBot) {
                BotPlayerManager.getInstance().stopBot(id);
            } else if (live.user != null && live.user.session != null) {
                live.user.session.disconnect();
            }
        }
        return java.util.Map.of("ok", true, "note", "Đã kick nhân vật khỏi server!");
    }

    private static Object handlePlayerRename(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        String name = strVal(b.get("name"), "").trim().toLowerCase().replaceAll("[^a-z0-9]", "");
        if (name.length() < 3 || name.length() > 14) {
            throw new IllegalArgumentException("Tên nhân vật phải từ 3 đến 14 ký tự chữ thường hoặc số!");
        }
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE players SET name = ? WHERE id = ?")) {
            ps.setString(1, name);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
        Char live = ServerManager.findCharById(id);
        if (live != null) {
            live.name = name;
            live.getService().updateInfoMe();
            if (live.zone != null) live.zone.getService().updateInfoChar(live);
        }
        return java.util.Map.of("ok", true, "note", "Đã đổi tên nhân vật thành: " + name);
    }

    private static Object handlePlayerDelete(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        BotPlayerManager.getInstance().removeBotByCharId(id, false);
        Char live = ServerManager.findCharById(id);
        if (live != null && live.user != null && live.user.session != null) {
            live.user.session.disconnect();
        }
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM players WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
        return java.util.Map.of("ok", true, "note", "Đã xóa nhân vật #" + id);
    }

    private static java.util.Map<String, Object> buildBotsDashboard() {
        List<BotPlayerManager.BotStatus> list = BotPlayerManager.getInstance().getBotStatuses();
        int active = 0, wander = 0, farm = 0, boss = 0;
        for (BotPlayerManager.BotStatus s : list) {
            if (s.active) {
                active++;
                if (s.activity != null && s.activity.startsWith("Tàn sát")) farm++;
                else if (s.activity != null && s.activity.startsWith("Săn Boss")) boss++;
                else wander++;
            }
        }
        java.util.Map<String, Object> res = new LinkedHashMap<>();
        res.put("ok", true);
        res.put("total", list.size());
        res.put("active", active);
        res.put("inactive", list.size() - active);
        res.put("wander", wander);
        res.put("farm", farm);
        res.put("boss", boss);
        res.put("bots", list);
        return res;
    }

    private static Object handleBotCreate(JSONObject b) {
        int count = intVal(b.get("count"), 10);
        String name = strVal(b.get("name"), "");
        int classId = intVal(b.get("classId"), -1);
        int level = intVal(b.get("level"), -1);
        int mapId = intVal(b.get("mapId"), 0);
        String job = strVal(b.get("job"), "auto");
        boolean vipLook = !Boolean.FALSE.equals(b.get("vipLook"));

        List<Integer> created = BotPlayerManager.getInstance().createBulkBots(count, name, classId, level, mapId, job, vipLook);
        return java.util.Map.of("ok", true, "created", created.size(), "ids", created, "note", "Đã tạo và đưa vào game " + created.size() + " Bot mới!");
    }

    private static boolean parseBotState(JSONObject b) {
        if (b == null) return true;
        Object enableObj = b.get("enable");
        if (enableObj instanceof Boolean) {
            return (Boolean) enableObj;
        }
        Object actObj = b.get("action");
        if (actObj != null) {
            String act = String.valueOf(actObj).trim().toLowerCase();
            if (act.equals("disable") || act.equals("stop") || act.equals("off") || act.equals("tat")) {
                return false;
            }
            if (act.equals("enable") || act.equals("start") || act.equals("on") || act.equals("bat")) {
                return true;
            }
        }
        Object onObj = b.get("on");
        if (onObj != null) {
            return intVal(onObj, 1) != 0;
        }
        return true;
    }

    private static Object handleBotToggle(JSONObject b) {
        int charId = intVal(b.get("charId"), intVal(b.get("id"), 0));
        boolean on = parseBotState(b);
        if (on) {
            BotPlayerManager.getInstance().addAndStartBot(charId);
        } else {
            BotPlayerManager.getInstance().stopBot(charId);
        }
        return java.util.Map.of("ok", true, "charId", charId, "on", on, "note", on ? "Đã bật Bot #" + charId + "!" : "Đã tắt Bot #" + charId + "!");
    }

    private static Object handleBotJob(JSONObject b) {
        String job = strVal(b.get("job"), "auto");
        int mapId = intVal(b.get("mapId"), 0);
        Object idsObj = b.get("ids");
        int updated = 0;
        if (idsObj instanceof List<?> list) {
            for (Object o : list) {
                int cid = intVal(o, 0);
                BotPlayer bp = BotPlayerManager.getInstance().getBotByCharId(cid);
                if (bp != null) {
                    bp.setJob(job, mapId);
                    updated++;
                }
            }
        } else {
            int cid = intVal(b.get("charId"), intVal(b.get("id"), 0));
            if (cid > 0) {
                BotPlayer bp = BotPlayerManager.getInstance().getBotByCharId(cid);
                if (bp != null) {
                    bp.setJob(job, mapId);
                    updated = 1;
                }
            } else {
                for (BotPlayer bp : BotPlayerManager.getInstance().getBots()) {
                    bp.setJob(job, mapId);
                    updated++;
                }
            }
        }
        return java.util.Map.of("ok", true, "note", "Đã giao việc cho " + updated + " Bot!");
    }

    private static Object handleBotLook(JSONObject b) {
        int cid = intVal(b.get("charId"), intVal(b.get("id"), 0));
        int count = 0;
        if (cid > 0) {
            BotPlayer bp = BotPlayerManager.getInstance().getBotByCharId(cid);
            if (bp != null) {
                bp.applyRandomVipLook();
                count = 1;
            }
        } else {
            for (BotPlayer bp : BotPlayerManager.getInstance().getBots()) {
                bp.applyRandomVipLook();
                count++;
            }
        }
        return java.util.Map.of("ok", true, "note", "Đã đổi Cải trang & Thú cưỡi VIP cho " + count + " Bot!");
    }

    private static Object handleBotDelete(JSONObject b) {
        int charId = intVal(b.get("charId"), intVal(b.get("id"), 0));
        BotPlayerManager.getInstance().removeBotByCharId(charId, true);
        return java.util.Map.of("ok", true, "note", "Đã xóa Bot #" + charId);
    }

    private static Object handleBotAll(JSONObject b) {
        boolean on = parseBotState(b);
        if (on) {
            BotPlayerManager.getInstance().startAllBots();
            return java.util.Map.of("ok", true, "on", true, "note", "Đã bật toàn bộ Bot!");
        } else {
            BotPlayerManager.getInstance().stopAllBots();
            return java.util.Map.of("ok", true, "on", false, "note", "Đã tắt toàn bộ Bot!");
        }
    }

    private static Object handleBotDeleteAll() {
        int del = BotPlayerManager.getInstance().deleteAllBots();
        return java.util.Map.of("ok", true, "deleted", del, "note", "Đã xóa toàn bộ " + del + " Bot!");
    }

    private static java.util.Map<String, Object> buildItemsList(java.util.Map<String, String> q) {
        String search = q.getOrDefault("q", "").trim().toLowerCase();
        int typeFilter = intVal(q.get("type"), -1);
        int page = Math.max(1, intVal(q.get("page"), 1));
        int size = Math.max(10, Math.min(100, intVal(q.get("size"), 30)));

        List<ItemTemplate> all = ItemManager.getInstance().getListItemTemplate();
        List<java.util.Map<String, Object>> matched = new ArrayList<>();
        if (all != null) {
            for (ItemTemplate t : all) {
                if (t == null) continue;
                if (typeFilter >= 0 && t.type != typeFilter) continue;
                if (!search.isEmpty() && !String.valueOf(t.id).equals(search)
                        && (t.name == null || !t.name.toLowerCase().contains(search))
                        && (t.description == null || !t.description.toLowerCase().contains(search))) {
                    continue;
                }
                java.util.Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", t.id);
                m.put("name", t.name);
                m.put("type", t.type);
                m.put("gender", t.gender);
                m.put("level", t.level);
                m.put("icon", t.icon);
                m.put("part", t.part);
                m.put("fashion", t.fashion);
                m.put("description", t.description);
                matched.add(m);
            }
        }
        int total = matched.size();
        int totalPages = Math.max(1, (total + size - 1) / size);
        page = Math.min(page, totalPages);
        int from = (page - 1) * size;
        int to = Math.min(total, from + size);
        return java.util.Map.of("ok", true, "rows", matched.subList(from, to), "total", total, "page", page, "totalPages", totalPages);
    }

    private static java.util.Map<String, Object> buildAccountsList(java.util.Map<String, String> q) throws Exception {
        String search = q.getOrDefault("q", "").trim();
        List<java.util.Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DbManager.getInstance().getConnection()) {
            String sql = "SELECT u.id, u.username, u.status, u.activated, u.coin, u.luong, u.role, u.tongnap, "
                    + "(SELECT GROUP_CONCAT(p.name SEPARATOR ', ') FROM players p WHERE p.user_id = u.id) AS char_names "
                    + "FROM users u WHERE (? = '' OR u.username LIKE ? OR u.id = ?) ORDER BY u.id DESC LIMIT 150";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, search);
                ps.setString(2, "%" + search + "%");
                ps.setInt(3, intVal(search, -999));
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        java.util.Map<String, Object> r = new LinkedHashMap<>();
                        r.put("id", rs.getInt("id"));
                        r.put("username", rs.getString("username"));
                        r.put("status", rs.getInt("status"));
                        r.put("activated", rs.getInt("activated"));
                        r.put("coin", rs.getLong("coin"));
                        r.put("luong", rs.getLong("luong"));
                        r.put("role", rs.getInt("role"));
                        r.put("tongnap", rs.getLong("tongnap"));
                        r.put("players", rs.getString("char_names") != null ? rs.getString("char_names") : "—");
                        rows.add(r);
                    }
                }
            }
        }
        return java.util.Map.of("ok", true, "rows", rows);
    }

    private static Object handleAccountSave(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        String username = strVal(b.get("username"), "").trim();
        String password = strVal(b.get("password"), "").trim();
        long luong = longVal(b.get("luong"), 100000000);
        long coin = longVal(b.get("coin"), 100000000);
        long tongnap = longVal(b.get("tongnap"), 10000000);
        int status = intVal(b.get("status"), 1);
        int role = intVal(b.get("role"), 0);

        try (Connection conn = DbManager.getInstance().getConnection()) {
            if (id <= 0) {
                if (username.isEmpty() || password.isEmpty()) {
                    throw new IllegalArgumentException("Vui lòng nhập Tài khoản và Mật khẩu!");
                }
                try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO users (username, password, status, activated, kichhoat, coin, luong, online, role, tongnap) VALUES (?, ?, ?, 1, 1, ?, ?, 0, ?, ?)")) {
                    ps.setString(1, username);
                    ps.setString(2, password);
                    ps.setInt(3, status);
                    ps.setLong(4, coin);
                    ps.setLong(5, luong);
                    ps.setInt(6, role);
                    ps.setLong(7, tongnap);
                    ps.executeUpdate();
                }
                return java.util.Map.of("ok", true, "note", "Đã tạo tài khoản mới: " + username);
            } else {
                if (!password.isEmpty()) {
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET password = ?, luong = ?, coin = ?, tongnap = ?, status = ?, role = ? WHERE id = ?")) {
                        ps.setString(1, password);
                        ps.setLong(2, luong);
                        ps.setLong(3, coin);
                        ps.setLong(4, tongnap);
                        ps.setInt(5, status);
                        ps.setInt(6, role);
                        ps.setInt(7, id);
                        ps.executeUpdate();
                    }
                } else {
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET luong = ?, coin = ?, tongnap = ?, status = ?, role = ? WHERE id = ?")) {
                        ps.setLong(1, luong);
                        ps.setLong(2, coin);
                        ps.setLong(3, tongnap);
                        ps.setInt(4, status);
                        ps.setInt(5, role);
                        ps.setInt(6, id);
                        ps.executeUpdate();
                    }
                }
                return java.util.Map.of("ok", true, "note", "Đã lưu thông tin tài khoản #" + id);
            }
        }
    }

    private static Object handleAccountDelete(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        try (Connection conn = DbManager.getInstance().getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM players WHERE user_id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id = ?")) {
                ps.setInt(1, id);
                ps.executeUpdate();
            }
        }
        return java.util.Map.of("ok", true, "note", "Đã xóa tài khoản #" + id);
    }

    private static java.util.Map<String, Object> buildGiftcodesList() throws Exception {
        List<java.util.Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id, code, type, coin, gold, yen, items FROM gift_codes ORDER BY id DESC LIMIT 100");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                java.util.Map<String, Object> r = new LinkedHashMap<>();
                r.put("id", rs.getInt("id"));
                r.put("code", rs.getString("code"));
                r.put("type", rs.getInt("type"));
                r.put("coin", rs.getLong("coin"));
                r.put("gold", rs.getLong("gold"));
                r.put("yen", rs.getLong("yen"));
                r.put("items", rs.getString("items"));
                rows.add(r);
            }
        }
        return java.util.Map.of("ok", true, "rows", rows);
    }

    @SuppressWarnings("unchecked")
    private static Object handleGiftcodeSave(JSONObject b) throws Exception {
        String code = strVal(b.get("code"), "").trim().toUpperCase();
        if (code.length() < 3) throw new IllegalArgumentException("Mã Giftcode phải từ 3 ký tự trở lên!");
        long coin = longVal(b.get("coin"), 0);
        long gold = longVal(b.get("gold"), 0);
        long yen = longVal(b.get("yen"), 0);
        int itemId = intVal(b.get("itemId"), -1);
        int itemQty = Math.max(1, intVal(b.get("itemQty"), 1));
        JSONArray itemsArr = new JSONArray();
        if (itemId > 0) {
            Item it = ItemFactory.getInstance().newItem(itemId);
            it.setQuantity(itemQty);
            it.isLock = false;
            it.expire = -1;
            itemsArr.add(it.toJSONObject());
        }
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                 "INSERT INTO gift_codes (server_id, type, code, coin, gold, yen, items, status) VALUES (1, 1, ?, ?, ?, ?, ?, 0)")) {
            ps.setString(1, code);
            ps.setLong(2, coin);
            ps.setLong(3, gold);
            ps.setLong(4, yen);
            ps.setString(5, itemsArr.toJSONString());
            ps.executeUpdate();
        }
        return java.util.Map.of("ok", true, "note", "Đã tạo Giftcode: " + code);
    }

    private static Object handleGiftcodeDelete(JSONObject b) throws Exception {
        int id = intVal(b.get("id"), 0);
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM gift_codes WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
        return java.util.Map.of("ok", true, "note", "Đã xóa Giftcode #" + id);
    }

    private static Object handleNotify(JSONObject b) {
        String text = strVal(b.get("text"), "").trim();
        int expRate = intVal(b.get("expRate"), -1);
        if (expRate >= 1) {
            Server.exp_server.clear();
            Server.exp_server.add(expRate);
            GlobalService.getInstance().chat("Hệ Thống", "Tỉ lệ kinh nghiệm (EXP) toàn máy chủ đã được điều chỉnh thành x" + expRate + "!");
            return java.util.Map.of("ok", true, "note", "Đã đổi tỉ lệ EXP toàn server thành x" + expRate);
        }
        if (!text.isEmpty()) {
            GlobalService.getInstance().chat("Hệ Thống", text);
        }
        return java.util.Map.of("ok", true, "note", "Đã phát thông báo toàn server!");
    }

    private static Object handleGiftAll(JSONObject b) throws Exception {
        long xu = longVal(b.get("xu"), 0);
        long yen = longVal(b.get("yen"), 0);
        long luong = longVal(b.get("luong"), 0);
        int itemId = intVal(b.get("itemId"), -1);
        int qty = Math.max(1, intVal(b.get("qty"), 1));

        List<Char> chars = ServerManager.getChars();
        int count = 0;
        for (Char c : chars) {
            if (c == null || c.isCleaned || c.isBot) continue;
            if (xu > 0) c.addCoin(xu);
            if (yen > 0) c.addYen(yen);
            if (luong > 0 && c.user != null) c.addGold((int) luong);
            if (itemId > 0) {
                Item it = ItemFactory.getInstance().newItem(itemId);
                it.setQuantity(qty);
                it.isLock = false;
                c.addItemToBag(it);
            }
            c.getService().updateInfoMe();
            c.serverMessage("Bạn vừa nhận được quà toàn server từ Admin!");
            count++;
        }
        GlobalService.getInstance().chat("Hệ Thống", "Admin vừa phát quà toàn máy chủ cho " + count + " người chơi đang online!");
        return java.util.Map.of("ok", true, "note", "Đã trao quà cho " + count + " người chơi đang online!");
    }

    private static String getTaskName(int taskId) {
        if (Task.arrTaskTemplate != null) {
            for (TaskTemplate t : Task.arrTaskTemplate) {
                if (t.getTaskId() == taskId) return t.getName();
            }
        }
        return "Nhiệm vụ #" + taskId;
    }

    private static int parseMapId(String mapRaw) {
        JSONArray arr = parseJsonArr(mapRaw);
        return arr.isEmpty() ? 22 : intVal(arr.get(0), 22);
    }

    private static JSONObject parseJsonObj(String raw) {
        try {
            if (raw != null && !raw.isBlank()) {
                Object o = JSONValue.parse(raw);
                if (o instanceof JSONObject jo) return jo;
            }
        } catch (Exception ignored) {
        }
        return new JSONObject();
    }

    private static JSONArray parseJsonArr(String raw) {
        try {
            if (raw != null && !raw.isBlank()) {
                Object o = JSONValue.parse(raw);
                if (o instanceof JSONArray ja) return ja;
            }
        } catch (Exception ignored) {
        }
        return new JSONArray();
    }

    private static java.util.Map<String, String> parseQuery(String rawQuery) {
        java.util.Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return map;
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            } else if (!pair.isBlank()) {
                map.put(URLDecoder.decode(pair, StandardCharsets.UTF_8), "");
            }
        }
        return map;
    }

    private static int intVal(Object o, int def) {
        if (o == null) return def;
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static long longVal(Object o, long def) {
        if (o == null) return def;
        if (o instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(o).trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static String strVal(Object o, String def) {
        return o == null ? def : String.valueOf(o);
    }

    // Legacy endpoints kept for compatibility with admin-panel/server.mjs
    private static void handleHealth(HttpExchange exchange) throws IOException {
        try {
            respond(exchange, 200, "{\"ok\":true,\"onlinePlayers\":" + ServerManager.getNumberOnline() + "}");
        } finally {
            exchange.close();
        }
    }

    private static void handleBroadcast(HttpExchange exchange) throws IOException {
        try {
            byte[] body = readBody(exchange.getRequestBody());
            JSONObject payload = (JSONObject) new JSONParser().parse(new String(body, StandardCharsets.UTF_8));
            String sender = normalized(payload.get("sender"), 40);
            String message = normalized(payload.get("message"), 500);
            GlobalService.getInstance().chat(sender.isBlank() ? "Hệ Thống" : sender, message);
            respond(exchange, 200, "{\"ok\":true,\"onlinePlayers\":" + ServerManager.getNumberOnline() + "}");
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"Broadcast failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleWorldBossTest(HttpExchange exchange) throws IOException {
        try {
            byte[] body = readBody(exchange.getRequestBody());
            JSONObject payload = (JSONObject) new JSONParser().parse(new String(body, StandardCharsets.UTF_8));
            long rawConfigId = ((Number) payload.getOrDefault("configId", 0L)).longValue();
            int onlinePlayers = WorldBossNotificationService.sendTest((int) rawConfigId);
            respond(exchange, 200, "{\"ok\":true,\"onlinePlayers\":" + onlinePlayers + "}");
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"World boss test failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleShinwaSync(HttpExchange exchange) throws IOException {
        try {
            byte[] body = readBody(exchange.getRequestBody());
            JSONObject payload = (JSONObject) new JSONParser().parse(new String(body, StandardCharsets.UTF_8));
            long rawId = ((Number) payload.getOrDefault("uniqueId", 0L)).longValue();
            long rawPrice = ((Number) payload.getOrDefault("price", 0L)).longValue();
            long rawTime = ((Number) payload.getOrDefault("time", 0L)).longValue();
            long rawStatus = ((Number) payload.getOrDefault("status", -1L)).longValue();
            boolean found = StallManager.getInstance().applyAdminUpdate((int) rawId, (int) rawPrice, (int) rawTime, (byte) rawStatus);
            respond(exchange, 200, "{\"ok\":true,\"found\":" + found + "}");
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"Shinwa sync failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleBotsList(HttpExchange exchange) throws IOException {
        try {
            List<BotPlayerManager.BotStatus> statuses = BotPlayerManager.getInstance().getBotStatuses();
            respond(exchange, 200, GSON.toJson(java.util.Map.of("ok", true, "bots", statuses)));
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"Bots list failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleBotStart(HttpExchange exchange) throws IOException {
        handleBotAction(exchange, true);
    }

    private static void handleBotStop(HttpExchange exchange) throws IOException {
        handleBotAction(exchange, false);
    }

    private static void handleBotAction(HttpExchange exchange, boolean start) throws IOException {
        try {
            byte[] body = readBody(exchange.getRequestBody());
            JSONObject payload = (JSONObject) new JSONParser().parse(new String(body, StandardCharsets.UTF_8));
            int charId = intVal(payload.get("charId"), 0);
            if (start) {
                BotPlayerManager.getInstance().startBot(charId);
            } else {
                BotPlayerManager.getInstance().stopBot(charId);
            }
            respond(exchange, 200, "{\"ok\":true,\"charId\":" + charId + "}");
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"Bot action failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleBotAdd(HttpExchange exchange) throws IOException {
        try {
            byte[] body = readBody(exchange.getRequestBody());
            JSONObject payload = (JSONObject) new JSONParser().parse(new String(body, StandardCharsets.UTF_8));
            int charId = intVal(payload.get("charId"), 0);
            boolean started = BotPlayerManager.getInstance().addAndStartBot(charId);
            respond(exchange, 200, "{\"ok\":true,\"started\":" + started + ",\"charId\":" + charId + "}");
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"Bot add failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleBotRemove(HttpExchange exchange) throws IOException {
        try {
            byte[] body = readBody(exchange.getRequestBody());
            JSONObject payload = (JSONObject) new JSONParser().parse(new String(body, StandardCharsets.UTF_8));
            int charId = intVal(payload.get("charId"), 0);
            BotPlayerManager.getInstance().removeBotByCharId(charId);
            respond(exchange, 200, "{\"ok\":true,\"charId\":" + charId + "}");
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"Bot remove failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static void handleBotStartAll(HttpExchange exchange) throws IOException {
        try {
            BotPlayerManager.getInstance().startAllBots();
            respond(exchange, 200, "{\"ok\":true}");
        } catch (Exception exception) {
            respond(exchange, 500, "{\"error\":\"Bot start all failed\"}");
        } finally {
            exchange.close();
        }
    }

    private static byte[] readBody(InputStream input) throws IOException {
        byte[] body = input.readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            throw new IllegalArgumentException("Payload too large");
        }
        return body;
    }

    private static String normalized(Object value, int maxLength) {
        if (value == null) return "";
        String text = String.valueOf(value).replaceAll("[\\r\\n\\t]+", " ").trim();
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=utf-8");
        headers.set("Cache-Control", "no-store");
        headers.set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
