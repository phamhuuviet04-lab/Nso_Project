package Exe_Z.bot.player;

import Exe_Z.db.jdbc.DbManager;
import Exe_Z.map.Map;
import Exe_Z.map.MapManager;
import Exe_Z.server.Config;
import Exe_Z.util.Log;
import Exe_Z.util.NinjaUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class BotPlayerManager {

    private static final String[] NAME_PREFIXES = {
        "naruto", "sasuke", "itachi", "kakashi", "minato", "madara", "obito", "sakura",
        "hinata", "gaara", "jiraiya", "tsunade", "hashirama", "tobirama", "shisui", "pain",
        "konan", "deidara", "kisame", "neji", "rocklee", "shikamaru", "boruto", "sarada",
        "katana", "shinobi", "raikage", "hokage", "akatsuki", "kurama", "susano", "sharingan"
    };
    private static final int[] DEFAULT_VILLAGE_MAPS = {22, 27, 1, 72, 10, 17, 32, 38, 43, 48};
    private static final int[] DEFAULT_FARM_MAPS = {2, 6, 11, 18, 28, 33, 39, 44, 54, 59, 63, 67, 78, 87, 139};

    private static final BotPlayerManager instance = new BotPlayerManager();
    private final List<BotPlayer> bots = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService scheduler;
    private boolean running = false;

    public static BotPlayerManager getInstance() {
        return instance;
    }

    public void ensureBotTable() {
        try (Connection conn = DbManager.getInstance().getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS `panel_bots` ("
                    + "`id` int(11) NOT NULL AUTO_INCREMENT,"
                    + "`char_id` int(11) NOT NULL,"
                    + "`name` varchar(50) NOT NULL DEFAULT '',"
                    + "`enabled` tinyint(1) NOT NULL DEFAULT 1,"
                    + "`created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "PRIMARY KEY (`id`),"
                    + "UNIQUE KEY `uniq_char_id` (`char_id`)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;");
        } catch (SQLException e) {
            Log.error("BotPlayerManager ensureBotTable error", e);
        }
    }

    public void start() {
        if (running) {
            return;
        }
        ensureBotTable();
        int botCount = Config.getInstance().getBotPlayerCount();
        scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(() -> {
            long now = System.currentTimeMillis();
            for (BotPlayer bot : bots) {
                if (bot != null && bot.isActive()) {
                    try {
                        bot.update(now);
                    } catch (Exception e) {
                        Log.error("BotPlayerManager update error: charId=" + bot.getCharId(), e);
                    }
                }
            }
        }, 1, 1, TimeUnit.SECONDS);
        loadAndAutoCreateBots(botCount);
        running = true;
        Log.info("BotPlayerManager started with " + botCount + " bots (active=" + getActiveBotCount() + ")");
    }

    public void stop() {
        running = false;
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
        for (BotPlayer bot : bots) {
            bot.stop();
        }
        bots.clear();
        Log.info("BotPlayerManager stopped");
    }

    public void addBot(BotPlayer bot) {
        if (bot != null && getBotByCharId(bot.getCharId()) == null) {
            bots.add(bot);
        }
    }

    public void removeBot(BotPlayer bot) {
        bots.remove(bot);
    }

    public List<BotPlayer> getBots() {
        return bots;
    }

    public int getActiveBotCount() {
        int count = 0;
        for (BotPlayer bot : bots) {
            if (bot.isActive()) {
                count++;
            }
        }
        return count;
    }

    public void startAll() {
        for (BotPlayer bot : bots) {
            if (!bot.isActive()) {
                bot.start();
            }
        }
    }

    public void stopAllBots() {
        ensureBotTable();
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement("UPDATE panel_bots SET enabled = 0")) {
            stmt.executeUpdate();
        } catch (SQLException ignored) {
        }
        for (BotPlayer bot : bots) {
            if (bot.isActive()) {
                bot.stop();
            }
        }
    }

    public void startAllBots() {
        ensureBotTable();
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement up = conn.prepareStatement("UPDATE panel_bots SET enabled = 1")) {
            up.executeUpdate();
        } catch (SQLException ignored) {
        }
        for (BotPlayer bot : bots) {
            if (!bot.isActive()) {
                bot.start();
            }
        }
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement("SELECT char_id FROM panel_bots WHERE enabled = 1")) {
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int charId = rs.getInt("char_id");
                    BotPlayer existing = getBotByCharId(charId);
                    if (existing == null) {
                        BotPlayer bot = new BotPlayer(charId);
                        if (bot.start()) {
                            bots.add(bot);
                        }
                    } else if (!existing.isActive()) {
                        existing.start();
                    }
                }
            }
        } catch (SQLException e) {
            Log.error("BotPlayerManager startAllBots error", e);
        }
    }

    public BotPlayer getBotByCharId(int charId) {
        for (BotPlayer bot : bots) {
            if (bot.getCharId() == charId) {
                return bot;
            }
        }
        return null;
    }

    public List<BotStatus> getBotStatuses() {
        ensureBotTable();
        List<BotStatus> statuses = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (BotPlayer bot : bots) {
            seen.add(bot.getCharId());
            int mapId = bot.getChar() != null ? bot.getChar().mapId : -1;
            Map m = mapId >= 0 ? MapManager.getInstance().find(mapId) : null;
            String mapName = (m != null && m.tilemap != null) ? m.tilemap.name : (mapId >= 0 ? ("Map #" + mapId) : "Chưa vào map");
            statuses.add(new BotStatus(
                bot.getCharId(),
                bot.getCharName(),
                bot.isActive(),
                mapId,
                mapName,
                bot.getChar() != null ? bot.getChar().level : 1,
                bot.getChar() != null ? bot.getChar().classId : 1,
                bot.getChar() != null ? bot.getChar().hp : 0,
                bot.getChar() != null ? bot.getChar().maxHP : 0,
                bot.getChar() != null ? bot.getChar().mp : 0,
                bot.getChar() != null ? bot.getChar().maxMP : 0,
                bot.getChar() != null ? bot.getChar().yen : 0,
                bot.getJob(),
                bot.getActivity()
            ));
        }
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT b.char_id, b.enabled, p.name, p.class FROM panel_bots b LEFT JOIN players p ON p.id = b.char_id ORDER BY b.id DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int cid = rs.getInt("char_id");
                if (!seen.contains(cid)) {
                    String nm = rs.getString("name");
                    if (nm == null || nm.isBlank()) nm = "bot_" + cid;
                    statuses.add(new BotStatus(cid, nm, false, -1, "Đã tắt", 1, rs.getInt("class"), 0, 1000, 0, 1000, 0, "auto", "Đã tắt"));
                }
            }
        } catch (SQLException ignored) {
        }
        return statuses;
    }

    public List<Integer> createBulkBots(int count, String customName, int classId, int level, int targetMapId, String job, boolean vipLook) {
        ensureBotTable();
        if (!running) {
            start();
        }
        int total = Math.max(1, Math.min(100, count));
        List<Integer> createdIds = new ArrayList<>();
        try (Connection conn = DbManager.getInstance().getConnection()) {
            for (int i = 0; i < total; i++) {
                String name = (total == 1 && customName != null && !customName.isBlank())
                        ? customName.trim().toLowerCase().replaceAll("[^a-z0-9]", "")
                        : generateUniqueBotName(conn);
                if (name.length() > 14) {
                    name = name.substring(0, 14);
                }
                if (name.length() < 3) {
                    name = "ninja" + NinjaUtils.nextInt(1000, 9999);
                }
                int gender = NinjaUtils.nextInt(0, 1);
                short head = (short) (gender == 0 ? 28 : 26);
                int chosenClass = (classId >= 1 && classId <= 6) ? classId : NinjaUtils.nextInt(1, 6);
                int chosenLevel = (level >= 1 && level <= 130) ? level : NinjaUtils.nextInt(45, 115);
                long exp = NinjaUtils.getExpFromLevel(chosenLevel);
                int mapId = targetMapId > 0 ? targetMapId
                        : ("farm".equalsIgnoreCase(job)
                            ? DEFAULT_FARM_MAPS[NinjaUtils.nextInt(DEFAULT_FARM_MAPS.length)]
                            : ("wander".equalsIgnoreCase(job)
                                ? DEFAULT_VILLAGE_MAPS[NinjaUtils.nextInt(DEFAULT_VILLAGE_MAPS.length)]
                                : (i % 2 == 0
                                    ? DEFAULT_VILLAGE_MAPS[NinjaUtils.nextInt(DEFAULT_VILLAGE_MAPS.length)]
                                    : DEFAULT_FARM_MAPS[NinjaUtils.nextInt(DEFAULT_FARM_MAPS.length)])));
                short[] xy = NinjaUtils.getXY(mapId);
                int x = (xy != null ? xy[0] : 500) + NinjaUtils.nextInt(-70, 70);
                int y = (xy != null ? xy[1] : 264);
                String mapJson = "[" + mapId + "," + x + "," + y + "]";
                String dataJson = "{\"sevenbeasts_id\":-1,\"numberUseExpanedBag\":0,\"pointAo\":0,\"limitKyNangSo\":0,\"auto\":{\"type_pick_item\":0,\"range\":-1},\"pointPhu\":0,\"not_received_exp\":false,\"pointVuKhi\":0,\"countLoopBoss\":2,\"pointUyDanh\":0,\"type_sevenbeasts\":-1,\"lastTimeOutClan\":-1,\"countGlory\":20,\"pointNon\":0,\"countPB\":1,\"timeCountDown\":0,\"countUseItemGlory\":6,\"hieuChien\":0,\"limitBangHoa\":0,\"count_arena\":1,\"pointNgocBoi\":0,\"exp\":" + exp + ",\"pointPB\":0,\"pointTinhTu\":0,\"reward\":\"[false,false,false,false,false]\",\"limitPhongLoi\":0,\"pointGangTay\":0,\"tayTiemNang\":0,\"tayKyNang\":0,\"war\":{\"rewarded\":false,\"faction\":-1,\"dead\":0,\"time\":-1,\"kill\":0,\"point\":0},\"pointNhan\":0,\"maskId\":-1,\"pointLien\":0,\"taskOrder\":\"[]\",\"countEnterFujukaSanctuary\":1,\"pointGiay\":0,\"countUseItemDungeo\":1,\"countFinishDay\":20,\"levelUpTime\":-1,\"expDown\":0,\"countUseItemBeast\":2,\"limitTiemNangSo\":0,\"coinMax\":1500000000,\"pointQuan\":0}";
                String potJson = "[" + (chosenLevel * 5) + "," + (chosenLevel * 3) + "," + (chosenLevel * 6) + "," + (chosenLevel * 6) + "]";

                int newCharId = -1;
                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO players(`user_id`, `server_id`, `name`, `gender`, `class`, `head`, `xu`, `yen`, `data`, `potential`, `map`, `saveCoordinate`, `skill`, `equiped`, `bag`, `box`, `mount`, `effect`, `friends`, `taskId`, `task`) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ins.setInt(1, 0);
                    ins.setInt(2, Config.getInstance().getServerID());
                    ins.setString(3, name);
                    ins.setInt(4, gender);
                    ins.setInt(5, chosenClass);
                    ins.setShort(6, head);
                    ins.setInt(7, 50000000);
                    ins.setInt(8, 50000000);
                    ins.setString(9, dataJson);
                    ins.setString(10, potJson);
                    ins.setString(11, mapJson);
                    ins.setInt(12, 22);
                    ins.setString(13, "[{\"id\":0,\"point\":0}]");
                    ins.setString(14, "[]");
                    ins.setString(15, "[]");
                    ins.setString(16, "[]");
                    ins.setString(17, "[]");
                    ins.setString(18, "[]");
                    ins.setString(19, "[]");
                    ins.setInt(20, 9);
                    ins.setString(21, "{\"count\":0,\"index\":0,\"id\":9}");
                    ins.executeUpdate();
                    try (ResultSet keys = ins.getGeneratedKeys()) {
                        if (keys.next()) {
                            newCharId = keys.getInt(1);
                        }
                    }
                }
                if (newCharId <= 0) {
                    try (PreparedStatement find = conn.prepareStatement("SELECT id FROM players WHERE name = ? ORDER BY id DESC LIMIT 1")) {
                        find.setString(1, name);
                        try (ResultSet rs = find.executeQuery()) {
                            if (rs.next()) newCharId = rs.getInt(1);
                        }
                    }
                }
                if (newCharId > 0) {
                    try (PreparedStatement pb = conn.prepareStatement("INSERT IGNORE INTO panel_bots (char_id, name, enabled) VALUES (?, ?, 1)")) {
                        pb.setInt(1, newCharId);
                        pb.setString(2, name);
                        pb.executeUpdate();
                    }
                    BotPlayer bot = new BotPlayer(newCharId);
                    if (job != null && !job.isBlank()) {
                        bot.setJob(job, 0);
                    }
                    if (bot.start()) {
                        if (!vipLook && bot.getChar() != null) {
                            bot.getChar().ID_HAIR = -1;
                            bot.getChar().ID_BODY = -1;
                            bot.getChar().ID_LEG = -1;
                            bot.getChar().ID_HORSE = -1;
                        }
                        bots.add(bot);
                        createdIds.add(newCharId);
                    }
                }
            }
        } catch (SQLException e) {
            Log.error("BotPlayerManager createBulkBots error", e);
        }
        return createdIds;
    }

    private String generateUniqueBotName(Connection conn) throws SQLException {
        for (int attempt = 0; attempt < 25; attempt++) {
            String base = NAME_PREFIXES[NinjaUtils.nextInt(NAME_PREFIXES.length)];
            String candidate = base + NinjaUtils.nextInt(10, 9999);
            if (candidate.length() > 14) {
                candidate = candidate.substring(0, 14);
            }
            try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM players WHERE name = ? LIMIT 1")) {
                ps.setString(1, candidate);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return candidate;
                    }
                }
            }
        }
        return "bot" + (System.currentTimeMillis() % 10000000L);
    }

    public boolean startBot(int charId) {
        ensureBotTable();
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE panel_bots SET enabled = 1 WHERE char_id = ?")) {
            ps.setInt(1, charId);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
        BotPlayer existing = getBotByCharId(charId);
        if (existing != null) {
            if (!existing.isActive()) {
                return existing.start();
            }
            return true;
        }
        BotPlayer bot = new BotPlayer(charId);
        boolean started = bot.start();
        if (started) {
            bots.add(bot);
        }
        return started;
    }

    public void stopBot(int charId) {
        ensureBotTable();
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE panel_bots SET enabled = 0 WHERE char_id = ?")) {
            ps.setInt(1, charId);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
        BotPlayer bot = getBotByCharId(charId);
        if (bot != null) {
            bot.stop();
        }
    }

    public boolean addAndStartBot(int charId) {
        ensureBotTable();
        try (Connection conn = DbManager.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("INSERT IGNORE INTO panel_bots (char_id, name, enabled) VALUES (?, ?, 1)")) {
            ps.setInt(1, charId);
            ps.setString(2, "bot_" + charId);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
        return startBot(charId);
    }

    public void removeBotByCharId(int charId) {
        removeBotByCharId(charId, false);
    }

    public void removeBotByCharId(int charId, boolean deletePlayerRow) {
        ensureBotTable();
        BotPlayer bot = getBotByCharId(charId);
        if (bot != null) {
            bot.stop();
            bots.remove(bot);
        }
        try (Connection conn = DbManager.getInstance().getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM panel_bots WHERE char_id = ?")) {
                ps.setInt(1, charId);
                ps.executeUpdate();
            }
            if (deletePlayerRow) {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM players WHERE id = ? AND user_id = 0")) {
                    ps.setInt(1, charId);
                    ps.executeUpdate();
                }
            }
        } catch (SQLException e) {
            Log.error("removeBotByCharId error", e);
        }
    }

    public int deleteAllBots() {
        ensureBotTable();
        int count = 0;
        for (BotPlayer bot : new ArrayList<>(bots)) {
            bot.stop();
            bots.remove(bot);
            count++;
        }
        try (Connection conn = DbManager.getInstance().getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate("DELETE FROM players WHERE id IN (SELECT char_id FROM panel_bots) AND user_id = 0");
            int dbDel = st.executeUpdate("DELETE FROM panel_bots");
            count = Math.max(count, dbDel);
        } catch (SQLException e) {
            Log.error("deleteAllBots error", e);
        }
        return count;
    }

    private void loadAndAutoCreateBots(int botCount) {
        Set<Integer> usedCharIds = new HashSet<>();
        try (Connection conn = DbManager.getInstance().getConnection()) {
            try (PreparedStatement stmt = conn.prepareStatement("SELECT char_id, enabled FROM panel_bots");
                 ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    usedCharIds.add(rs.getInt("char_id"));
                }
            }
            try (PreparedStatement stmt = conn.prepareStatement("SELECT char_id FROM panel_bots WHERE enabled = 1");
                 ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int charId = rs.getInt("char_id");
                    if (getBotByCharId(charId) == null) {
                        BotPlayer bot = new BotPlayer(charId);
                        if (bot.start()) {
                            bots.add(bot);
                            Log.info("Loaded bot from DB: charId=" + charId);
                        }
                    }
                }
            }
        } catch (SQLException e) {
            Log.error("BotPlayerManager loadFromDb error", e);
        }
        if (bots.size() < botCount) {
            int needed = botCount - bots.size();
            createBulkBots(needed, "", -1, -1, 0, "auto", true);
        }
    }

    public static class BotStatus {
        public final int charId;
        public final String name;
        public final boolean active;
        public final int mapId;
        public final String mapName;
        public final int level;
        public final int classId;
        public final int hp;
        public final int maxHp;
        public final int mp;
        public final int maxMp;
        public final long yen;
        public final String job;
        public final String activity;

        public BotStatus(int charId, String name, boolean active, int mapId, String mapName, int level, int classId, int hp, int maxHp, int mp, int maxMp, long yen, String job, String activity) {
            this.charId = charId;
            this.name = name;
            this.active = active;
            this.mapId = mapId;
            this.mapName = mapName;
            this.level = level;
            this.classId = classId;
            this.hp = hp;
            this.maxHp = maxHp;
            this.mp = mp;
            this.maxMp = maxMp;
            this.yen = yen;
            this.job = job;
            this.activity = activity;
        }
    }
}
