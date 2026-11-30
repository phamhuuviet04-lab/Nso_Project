package Exe_Z.bot.player;

import Exe_Z.admin.AdminService;
import Exe_Z.constants.MapName;
import Exe_Z.convert.Converter;
import Exe_Z.db.jdbc.DbManager;
import Exe_Z.item.Equip;
import Exe_Z.item.Item;
import Exe_Z.item.ItemFactory;
import Exe_Z.item.ItemTemplate;
import Exe_Z.item.Mount;
import Exe_Z.map.Map;
import Exe_Z.map.MapManager;
import Exe_Z.mob.Mob;
import Exe_Z.model.Char;
import Exe_Z.model.User;
import Exe_Z.network.NoService;
import Exe_Z.server.GameData;
import Exe_Z.server.ServerManager;
import Exe_Z.skill.Skill;
import Exe_Z.util.Log;
import Exe_Z.util.NinjaUtils;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import org.json.simple.JSONArray;

public class BotPlayer {

    private static final int[] VILLAGE_MAPS = {22, 27, 1, 72, 10, 17, 32, 38, 43, 48};
    private static final int[] FARM_MAPS = {2, 6, 11, 18, 28, 33, 39, 44, 54, 59, 63, 67, 78, 87, 139};
    private static final int[] VIP_MOUNTS = {830, 850, 1076, 1175, 1250, 798, 802, 803, 804, 776, 777, 524};
    private static final short[][] VIP_COSTUMES = {
        {180, 181, 182}, // Akatsuki Nam
        {183, 184, 185}, // Akatsuki Nu
        {230, 231, 232}, // Obito
        {233, 234, 235}, // Sakura
        {37, 38, 39},    // Thien Nguyet Chi Nu
        {40, 41, 42},    // Nhat Tu Lam Phong
        {55, 56, 57},    // Shiraiji
        {58, 59, 60},    // Hajiro
        {174, 175, 176}, // Ao Ngu Than
        {177, 178, 179}  // Ao Tan Thoi
    };
    private static final int[] CLASS_WEAPONS = {194, 94, 114, 99, 109, 104, 119};

    private final int charId;
    private Char botChar;
    private User user;
    private BotPlayerAI ai;
    private boolean active = false;
    private String job = "auto"; // auto, wander, farm, boss
    private String activity = "Chờ vào game";
    private boolean vipLook = true;
    private long lastSave = 0;
    private long lastMoveTime = 0;
    private short anchorX = -1;
    private short anchorY = -1;
    private static final long SAVE_INTERVAL = 60000;

    public BotPlayer(int charId) {
        this.charId = charId;
    }

    public boolean start() {
        try {
            botChar = new Char(charId);
            if (!botChar.load()) {
                Log.error("BotPlayer: cannot load char " + charId);
                return false;
            }
            botChar.isBot = true;
            botChar.isHuman = false;
            user = new User(null, "bot_" + charId, "", "");
            user.gold = 999999;
            user.tongnap = 1000000;
            user.activated = 1;
            botChar.user = user;
            botChar.setService(NoService.getInstance());
            if (botChar.classId <= 0) {
                botChar.classId = (byte) NinjaUtils.nextInt(1, 6);
            }
            if (botChar.level < 20) {
                AdminService.getInstance().setLevel(botChar, NinjaUtils.nextInt(40, 110));
            }
            ensureWeaponAndSkills();
            if (vipLook) {
                applyRandomVipLook();
            }
            botChar.hp = botChar.maxHP;
            botChar.mp = botChar.maxMP;
            botChar.isDead = false;
            if (botChar.head < 0) {
                botChar.head = (short) (botChar.gender == 0 ? 28 : 26);
            }
            if (botChar.taskId <= 0) {
                botChar.taskId = 1;
            }
            int map = botChar.mapId;
            if ("farm".equals(job) || "boss".equals(job)) {
                map = pickFarmMapForLevel(botChar.level);
            } else if ("wander".equals(job) && !isVillageOrSchool(map)) {
                map = VILLAGE_MAPS[NinjaUtils.nextInt(VILLAGE_MAPS.length)];
            }
            int zoneId = NinjaUtils.randomZoneId(map);
            if (zoneId == -1) {
                map = botChar.saveCoordinate > 0 ? botChar.saveCoordinate : MapName.LANG_TONE;
                zoneId = NinjaUtils.randomZoneId(map);
                if (zoneId == -1) {
                    zoneId = 0;
                }
            }
            short[] xy = NinjaUtils.getXY(map);
            if (xy != null && (botChar.x <= 0 || botChar.y <= 0 || botChar.mapId != map)) {
                botChar.setXY((short) (xy[0] + NinjaUtils.nextInt(-80, 80)), xy[1]);
            }
            botChar.mapId = (short) map;
            anchorX = botChar.x;
            anchorY = botChar.y;

            ServerManager.addChar(botChar);
            MapManager.getInstance().joinZone(botChar, map, zoneId);
            ai = new BotPlayerAI(this);
            active = true;
            lastSave = System.currentTimeMillis();
            setOnlineInDb(true);
            updateActivityLabel();
            Log.info("BotPlayer started: char=" + botChar.name + " lv=" + botChar.level + " class=" + botChar.classId + " map=" + map + " zone=" + zoneId);
            return true;
        } catch (Exception e) {
            Log.error("BotPlayer start error", e);
            return false;
        }
    }

    public void ensureWeaponAndSkills() {
        if (botChar == null) return;
        try {
            int cid = Math.max(1, Math.min(6, (int) botChar.classId));
            if (botChar.equipment[ItemTemplate.TYPE_VUKHI] == null) {
                Item wp = ItemFactory.getInstance().newItem(CLASS_WEAPONS[cid]);
                wp.next(16);
                Equip eq = Converter.getInstance().toEquip(wp);
                eq.isLock = true;
                botChar.equipment[ItemTemplate.TYPE_VUKHI] = eq;
            }
            int[] levels = {1, 10, 20, 30, 40, 50, 60, 70};
            for (int lv : levels) {
                if (lv > botChar.level) break;
                Skill sk = GameData.getInstance().getSkillWithLevel(botChar.classId, lv);
                if (sk != null) {
                    boolean has = false;
                    for (Skill my : botChar.vSkill) {
                        if (my.template.id == sk.template.id) {
                            has = true;
                            break;
                        }
                    }
                    if (!has) {
                        Skill newSk = Converter.getInstance().newSkill(sk);
                        botChar.vSkill.add(newSk);
                        if (newSk.template.type == Skill.SKILL_AUTO_USE) {
                            botChar.vSupportSkill.add(newSk);
                        } else {
                            botChar.vSkillFight.add(newSk);
                        }
                    }
                }
            }
            if (!botChar.vSkillFight.isEmpty()) {
                botChar.selectedSkill = botChar.vSkillFight.get(botChar.vSkillFight.size() - 1);
            }
            botChar.setAbility();
            botChar.setFashion();
        } catch (Exception ignored) {
        }
    }

    public void applyRandomVipLook() {
        if (botChar == null) return;
        try {
            short[] c = VIP_COSTUMES[NinjaUtils.nextInt(VIP_COSTUMES.length)];
            botChar.ID_HAIR = c[0];
            botChar.ID_BODY = c[1];
            botChar.ID_LEG = c[2];
            botChar.haoQuang = 2;
            if (NinjaUtils.nextInt(100) < 75) {
                int mid = VIP_MOUNTS[NinjaUtils.nextInt(VIP_MOUNTS.length)];
                Item mItem = ItemFactory.getInstance().newItem(mid);
                Mount m = Converter.getInstance().toMount(mItem);
                m.randomOptionMount();
                botChar.mount[4] = m;
                if (m.template.fashion > -1) {
                    botChar.ID_HORSE = m.template.fashion;
                } else {
                    botChar.ID_HORSE = -1;
                }
            }
            if (botChar.zone != null) {
                botChar.zone.getService().loadMount(botChar);
                botChar.zone.getService().updateInfoChar(botChar);
            }
        } catch (Exception ignored) {
        }
    }

    private boolean isVillageOrSchool(int mapId) {
        for (int m : VILLAGE_MAPS) {
            if (m == mapId) return true;
        }
        return false;
    }

    private int pickFarmMapForLevel(int lv) {
        if (lv < 20) return 2;
        if (lv < 30) return 18;
        if (lv < 40) return 33;
        if (lv < 50) return 44;
        if (lv < 60) return 54;
        if (lv < 70) return 59;
        if (lv < 80) return 67;
        if (lv < 90) return 78;
        if (lv < 100) return 87;
        return 139;
    }

    public void teleportToMap(int mapId) {
        if (botChar == null) return;
        Map map = MapManager.getInstance().find(mapId);
        if (map != null) {
            int zId = NinjaUtils.randomZoneId(mapId);
            if (zId < 0) zId = 0;
            botChar.outZone();
            short[] xy = NinjaUtils.getXY(mapId);
            if (xy != null) {
                botChar.setXY((short) (xy[0] + NinjaUtils.nextInt(-60, 60)), xy[1]);
            }
            botChar.mapId = (short) mapId;
            anchorX = botChar.x;
            anchorY = botChar.y;
            map.joinZone(botChar, zId);
            updateActivityLabel();
        }
    }

    public void setJob(String newJob, int targetMapId) {
        if (newJob != null && !newJob.isBlank()) {
            this.job = newJob.trim().toLowerCase();
        }
        if (targetMapId > 0) {
            teleportToMap(targetMapId);
        } else if ("farm".equals(this.job) && botChar != null && isVillageOrSchool(botChar.mapId)) {
            teleportToMap(pickFarmMapForLevel(botChar.level));
        } else if ("wander".equals(this.job) && botChar != null && !isVillageOrSchool(botChar.mapId)) {
            teleportToMap(VILLAGE_MAPS[NinjaUtils.nextInt(VILLAGE_MAPS.length)]);
        }
        updateActivityLabel();
    }

    private void updateActivityLabel() {
        if (!active || botChar == null || botChar.zone == null) {
            activity = "Đã tắt";
            return;
        }
        String mapName = botChar.zone.tilemap != null ? botChar.zone.tilemap.name : ("Map #" + botChar.mapId);
        boolean hasMobs = !botChar.zone.getMonsters().isEmpty();
        if ("farm".equals(job) || ("auto".equals(job) && hasMobs)) {
            activity = "Tàn sát quái · " + mapName;
        } else if ("boss".equals(job)) {
            activity = "Săn Boss · " + mapName;
        } else {
            activity = "Đi dạo · " + mapName;
        }
    }

    public void update(long now) {
        if (!active || botChar == null) {
            return;
        }
        if (botChar.isDead) {
            botChar.wakeUpFromDead();
            return;
        }
        if (botChar.hp < botChar.maxHP) {
            botChar.hp = botChar.maxHP;
        }
        if (botChar.mp < botChar.maxMP) {
            botChar.mp = botChar.maxMP;
        }
        if (botChar.zone != null) {
            List<Mob> mobs = botChar.zone.getMonsters();
            boolean shouldFarm = "farm".equals(job) || "boss".equals(job) || ("auto".equals(job) && !mobs.isEmpty());
            if (shouldFarm && !mobs.isEmpty()) {
                botChar.modAutoTanSat = true;
                botChar.modAutoHutDo = true;
                botChar.modAutoHpMp = true;
                botChar.updateModFeatures();
            } else {
                botChar.modAutoTanSat = false;
                wander(now);
            }
            updateActivityLabel();
        }
        if (now - lastSave > SAVE_INTERVAL) {
            save();
            lastSave = now;
        }
    }

    public void wander(long now) {
        if (botChar == null || botChar.zone == null) {
            return;
        }
        if (now - lastMoveTime < 2200) {
            return;
        }
        lastMoveTime = now;
        if (anchorX <= 0) {
            anchorX = botChar.x;
            anchorY = botChar.y;
        }
        int dx = NinjaUtils.nextInt(-70, 70);
        short nextX = (short) Math.max(60, Math.min((botChar.zone.tilemap.tmw * 24) - 60, anchorX + dx));
        botChar.x = nextX;
        try {
            botChar.zone.getService().playerMove(botChar);
        } catch (Exception ignored) {
        }
    }

    public void stop() {
        active = false;
        activity = "Đã tắt";
        if (ai != null) {
            ai.setRunning(false);
        }
        setOnlineInDb(false);
        save();
        if (botChar != null) {
            botChar.modAutoTanSat = false;
            botChar.outZone();
            ServerManager.removeChar(botChar);
        }
        Log.info("BotPlayer stopped: char=" + (botChar != null ? botChar.name : "null"));
    }

    private void setOnlineInDb(boolean online) {
        if (botChar == null) {
            return;
        }
        try (java.sql.Connection conn = DbManager.getInstance().getConnection(DbManager.GAME);
             PreparedStatement stmt = conn.prepareStatement("UPDATE `players` SET `online` = ? WHERE `id` = ? LIMIT 1;")) {
            stmt.setInt(1, online ? 1 : 0);
            stmt.setInt(2, botChar.id);
            stmt.executeUpdate();
        } catch (SQLException e) {
            Log.error("BotPlayer setOnline error", e);
        }
    }

    private void save() {
        if (botChar == null) {
            return;
        }
        try (java.sql.Connection conn = DbManager.getInstance().getConnection(DbManager.GAME);
             PreparedStatement stmt = conn.prepareStatement("UPDATE `players` SET `map`=?,`taskId`=?,`online`=? WHERE `id`=? LIMIT 1;")) {
            JSONArray map = new JSONArray();
            map.add((long) botChar.mapId);
            map.add((long) botChar.x);
            map.add((long) botChar.y);
            stmt.setString(1, map.toJSONString());
            stmt.setInt(2, botChar.taskId);
            stmt.setInt(3, active ? 1 : 0);
            stmt.setInt(4, botChar.id);
            stmt.executeUpdate();
        } catch (SQLException e) {
            Log.error("BotPlayer save error", e);
        }
    }

    public Char getChar() {
        return botChar;
    }

    public boolean isActive() {
        return active;
    }

    public int getCharId() {
        return charId;
    }

    public String getCharName() {
        return botChar != null ? botChar.name : ("bot_" + charId);
    }

    public String getJob() {
        return job;
    }

    public String getActivity() {
        return activity;
    }
}
