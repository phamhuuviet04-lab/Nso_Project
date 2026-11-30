/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package Exe_Z.admin;

import Exe_Z.constants.CMDInputDialog;
import Exe_Z.constants.CMDMenu;
import Exe_Z.constants.ItemName;
import Exe_Z.convert.Converter;
import Exe_Z.event.Event;
import Exe_Z.event.LunarNewYear;
import Exe_Z.item.Item;
import Exe_Z.item.ItemFactory;
import Exe_Z.map.Map;
import Exe_Z.map.MapManager;
import Exe_Z.mob.Mob;
import Exe_Z.mob.MobManager;
import Exe_Z.mob.MobTemplate;
import Exe_Z.model.Char;
import Exe_Z.model.InputDialog;
import Exe_Z.model.Menu;
import Exe_Z.model.WarMember;
import Exe_Z.option.ItemOption;
import Exe_Z.server.GameData;
import Exe_Z.server.Server;
import Exe_Z.server.ServerManager;
import Exe_Z.skill.Skill;
import Exe_Z.model.Clazz;
import Exe_Z.skill.SkillTemplate;
import Exe_Z.bot.player.BotPlayerManager;
import Exe_Z.store.ItemStore;
import Exe_Z.store.StoreManager;
import Exe_Z.map.TileMap;
import Exe_Z.map.Waypoint;
import Exe_Z.util.NinjaUtils;
import java.util.List;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;


public class AdminService {

    private static final AdminService instance = new AdminService();

    public static AdminService getInstance() {
        return instance;
    }

    public void addEquipment(Char p, String[] args) {
        try {
            int level = -1;
            int upgrade = 0;
            int sys = p.getSys();
            int gender = p.gender;
            boolean max = true;
            int tl = 0;
            for (int i = 1; i < args.length; i++) {
                boolean hP = i + 1 <= args.length;
                if (hP) {
                    if (args[i].equals("lv")) {
                        level = Integer.parseInt(args[++i]);
                    } else if (args[i].equals("up")) {
                        upgrade = Integer.parseInt(args[++i]);
                    } else if (args[i].equals("he")) {
                        sys = Integer.parseInt(args[++i]);
                    } else if (args[i].equals("max")) {
                        max = Integer.parseInt(args[++i]) == 1;
                    } else if (args[i].equals("nv")) {
                        gender = Integer.parseInt(args[++i]);
                    } else if (args[i].equals("tl")) {
                        tl = Integer.parseInt(args[++i]);
                    }
                }
            }
            if (level <= 10) {
                p.serverMessage("Hãy nhập level lớn hơn 10.");
                return;
            }
            if (upgrade < 0) {
                p.serverMessage("Hãy nhập upgrade lớn hơn 0.");
                return;
            }
            if (gender != 0 && gender != 1) {
                p.serverMessage("Giới tính là 0 hoặc 1");
                return;
            }
            if (tl < 0 || tl > 9) {
                p.serverMessage("Hãy nhập tinh luyện từ 0 đến 9");
                return;
            }
            if (sys < 0 || sys > 3) {
                p.serverMessage("Hệ không hợp lệ");
                return;
            }
            int sys2 = sys;
            if (level % 10 == 0) {
                sys2 = p.classId;
            }
            Item item = null;
            if (level >= 90 && level < 99) {
                int itemID = -1;
                int i = level % 10;
                switch (i) {
                    case 0:
                        switch (p.classId) {
                            case 1:
                                itemID = ItemName.THAI_DUONG_VO_CUC_KIEM;
                                break;
                            case 2:
                                itemID = ItemName.THAI_DUONG_THIEN_HOA_TIEU;
                                break;
                            case 3:
                                itemID = ItemName.THAI_DUONG_TANG_HON_DAO;
                                break;
                            case 4:
                                itemID = ItemName.THAI_DUONG_BANG_THAN_CUNG;
                                break;
                            case 5:
                                itemID = ItemName.THAI_DUONG_CHIEN_LUC_DAO;
                                break;
                            case 6:
                                itemID = ItemName.THAI_DUONG_HOANG_PHONG_PHIEN;
                                break;
                            default:
                                break;
                        }
                        break;

                    case 1:
                        if (gender == 1) {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_NGOA;
                        } else {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_NGOA_NU;
                        }
                        break;

                    case 2:
                        itemID = ItemName.THAI_DUONG_COT_NGOC_PHU;
                        break;

                    case 3:
                        if (gender == 1) {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_HA_GIAP;
                        } else {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_HA_GIAP_NU;
                        }
                        break;

                    case 4:
                        itemID = ItemName.THAI_DUONG_COT_NGOC_BOI;
                        break;

                    case 5:
                        if (gender == 1) {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_THU;
                        } else {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_THU_NU;
                        }
                        break;

                    case 6:
                        itemID = ItemName.THAI_DUONG_COT_NGOC_GIOI;
                        break;

                    case 7:
                        if (gender == 1) {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_GIAP;
                        } else {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_GIAP_NU;
                        }
                        break;

                    case 8:
                        itemID = ItemName.THAI_DUONG_COT_NGOC_LIEN;
                        break;

                    case 9:
                        if (gender == 1) {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_TUYEN;
                        } else {
                            itemID = ItemName.THAI_DUONG_COT_NGOC_TRAM;
                        }
                        break;

                }
                if (itemID != -1) {
                    item = ItemFactory.getInstance().newItem9X(itemID, max);
                }

            } else {
                ItemStore itemStore = StoreManager.getInstance().getEquipment(level, sys2, gender);
                if (itemStore != null) {
                    item = Converter.getInstance().toItem(itemStore,
                            max ? Converter.MAX_OPTION : Converter.RANDOM_OPTION);
                    p.addItemToBag(item);
                }
            }
            if (item != null) {
                item.next(upgrade);
                item.setLock(true);
                if (tl > 0) {
                    ItemOption option = new ItemOption(85, 0);
                    item.options.add(option);
                    switch (item.template.type) {
                        case 0: {
                            int[] optionId = {95, 96, 97};
                            item.options.add(new ItemOption(optionId[item.sys - 1], 5));
                            item.options.add(new ItemOption(79, 5));
                            break;
                        }
                        case 1: {
                            item.options.add(new ItemOption(87, NinjaUtils.nextInt(250, 400)));
                            int[] optionId = {88, 89, 90};
                            item.options.add(new ItemOption(optionId[item.sys - 1], NinjaUtils.nextInt(350, 600)));
                            break;
                        }
                        case 2:
                            item.options.add(new ItemOption(80, NinjaUtils.nextInt(24, 28)));
                            item.options.add(new ItemOption(91, NinjaUtils.nextInt(10, 14)));
                            break;
                        case 3:
                            item.options.add(new ItemOption(81, 5));
                            item.options.add(new ItemOption(79, 5));
                            break;
                        case 4:
                            item.options.add(new ItemOption(86, NinjaUtils.nextInt(76, 124)));
                            item.options.add(new ItemOption(94, NinjaUtils.nextInt(76, 124)));
                            break;
                        case 5: {
                            int[] optionId = {95, 96, 97};
                            item.options.add(new ItemOption(optionId[item.sys - 1], 5));
                            item.options.add(new ItemOption(92, NinjaUtils.nextInt(9, 11)));
                            break;
                        }
                        case 6:
                            item.options.add(new ItemOption(83, NinjaUtils.nextInt(250, 450)));
                            item.options.add(new ItemOption(82, NinjaUtils.nextInt(250, 450)));
                            break;
                        case 7: {
                            int[] optionId = {95, 96, 97};
                            item.options.add(new ItemOption(optionId[item.sys - 1], 5));
                            optionId = new int[]{88, 89, 90};
                            item.options.add(new ItemOption(optionId[item.sys - 1], NinjaUtils.nextInt(350, 600)));
                            break;
                        }
                        case 8:
                            item.options.add(new ItemOption(83, NinjaUtils.nextInt(250, 450)));
                            item.options.add(new ItemOption(84, NinjaUtils.nextInt(76, 124)));
                            break;
                        case 9:
                            item.options.add(new ItemOption(84, NinjaUtils.nextInt(76, 124)));
                            item.options.add(new ItemOption(82, NinjaUtils.nextInt(250, 450)));
                            break;
                        default:
                            break;
                    }
                    for (int i = option.param; i < tl; i++) {
                        for (ItemOption option1 : item.options) {
                            if (option1.optionTemplate.type != 8 || option1.optionTemplate.id == 85) {
                                continue;
                            }
                            switch (option1.optionTemplate.id) {
                                case 94: {
                                    int[] percentIncreases = new int[]{10, 10, 10, 20, 20, 30, 40, 50, 60};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 86: {
                                    int[] percentIncreases = new int[]{25, 30, 35, 40, 50, 60, 80, 115, 165};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 87: {
                                    int[] percentIncreases = new int[]{50, 60, 70, 90, 130, 180, 250, 330,
                                        500};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 88:
                                case 89:
                                case 90: {
                                    int[] percentIncreases = new int[]{50, 70, 100, 140, 190, 250, 320, 400,
                                        500};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 92: {
                                    int[] percentIncreases = new int[]{5, 5, 5, 5, 5, 5, 10, 10, 20};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 95:
                                case 96:
                                case 97: {
                                    int[] percentIncreases = new int[]{5, 5, 5, 5, 5, 5, 10, 10, 15};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 82:
                                case 83: {
                                    int[] percentIncreases = new int[]{40, 60, 80, 100, 140, 220, 300, 420,
                                        590};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 84: {
                                    int[] percentIncreases = new int[]{25, 30, 35, 40, 50, 60, 80, 115, 165};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 79: {
                                    int[] percentIncreases = new int[]{1, 2, 2, 2, 2, 2, 3, 3, 4};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 81: {
                                    int[] percentIncreases = new int[]{1, 2, 2, 2, 2, 2, 3, 3, 4};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 80: {
                                    int[] percentIncreases = new int[]{5, 5, 5, 5, 10, 10, 15, 15, 20};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                case 91: {
                                    int[] percentIncreases = new int[]{5, 5, 5, 5, 5, 5, 10, 10, 15};
                                    option1.param += percentIncreases[option.param];
                                    break;
                                }
                                default:
                                    break;
                            }
                        }
                        option.param++;
                    }
                }
                p.addItemToBag(item);
            } else {
                p.serverMessage("Không tìm thấy vật phẩm này!");
            }
        } catch (NumberFormatException e) {
            p.serverMessage("Lệnh không hợp lệ! " + e.getMessage());
        }
    }

    public void addGem(Char p, String[] args) {
        int itemID = -1;
        int upgrade = 1;
        boolean max = true;
        for (int i = 1; i < args.length; i++) {
            boolean hP = i + 1 <= args.length;
            if (hP) {
                if (args[i].equals("id")) {
                    itemID = Integer.parseInt(args[++i]);
                } else if (args[i].equals("u")) {
                    upgrade = Integer.parseInt(args[++i]);
                } else if (args[i].equals("m")) {
                    max = Integer.parseInt(args[++i]) == 1;
                }
            }
        }
        if (itemID == -1) {
            p.serverMessage("Hãy nhập mã vật phẩm!");
            return;
        }
        if (itemID != ItemName.HUYEN_TINH_NGOC && itemID != ItemName.HUYET_NGOC && itemID != ItemName.LAM_TINH_NGOC
                && itemID != ItemName.LUC_NGOC) {
            p.serverMessage("Vật phẩm này không phải ngọc!");
            return;
        }
        if (upgrade < 1 || upgrade > 10) {
            p.serverMessage("Cấp ngọc từ 1 đến 10!");
            return;
        }
        Item item = ItemFactory.getInstance().newGem(itemID, max);
        item.setLock(true);
        for (int i = item.upgrade; i < upgrade; i++) {
            item.upgrade++;
            for (ItemOption option : item.options) {
                switch (option.optionTemplate.id) {
                    case 73:
                        // tấn công
                        if (option.param > 0) {
                            int[] paramUp = {0, 50, 100, 150, 200, 250, 300, 350, 400, 450};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 50;
                        }
                        break;
                    case 115:
                        // né đòn
                        if (option.param > 0) {
                            int[] paramUp = {0, 10, 20, 30, 40, 50, 60, 70, 80, 90};
                            option.param += paramUp[i];
                        } else {
                            int[] paramUp = {0, 60, 40, 20, 20, 15, 15, 10, 10, 5};
                            option.param -= paramUp[i];
                        }
                        break;
                    case 124:
                        // giảm trừ sát thương
                        if (option.param > 0) {
                            int[] paramUp = {0, 10, 15, 20, 25, 30, 35, 40, 45, 50};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 20;
                        }
                        break;
                    case 114:
                        // chí mạng
                        if (option.param > 0) {
                            int[] paramUp = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 4;
                        }
                        break;
                    case 126:
                        // phản đòn
                        if (option.param > 0) {
                            int[] paramUp = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 4;
                        }
                        break;
                    case 118:
                        // kháng tất cả
                        if (option.param > 0) {
                            int[] paramUp = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
                            option.param += paramUp[i];
                        } else {
                            int[] paramUp = {0, 20, 20, 20, 15, 15, 15, 10, 10, 5};
                            option.param -= paramUp[i];
                        }
                        break;
                    case 102:
                        // sát thương lên quái
                        if (option.param > 0) {
                            int[] paramUp = {0, 100, 200, 400, 600, 800, 1000, 1200, 1400, 1600};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 200;
                        }
                        break;
                    case 105:
                        // sát thương chí mạng
                        if (option.param > 0) {
                            int[] paramUp = {0, 100, 200, 300, 400, 500, 600, 700, 900, 1200};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 200;
                        }
                        break;
                    case 103:
                        // sát thương lên người
                        if (option.param > 0) {
                            int[] paramUp = {0, 100, 150, 160, 170, 200, 220, 250, 300, 350};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 150;
                        }
                        break;
                    case 121:
                        // kháng sát thương chí mạng
                        if (option.param > 0) {
                            int[] paramUp = {0, 1, 2, 2, 2, 3, 3, 3, 4, 5};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 4;
                        }
                        break;
                    case 117:
                    case 125:
                        // hp, mp tối đa
                        if (option.param > 0) {
                            int[] paramUp = {0, 100, 150, 200, 250, 300, 350, 400, 450, 500};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 150;
                        }
                        break;
                    case 116:
                        // chính xác
                        if (option.param > 0) {
                            int[] paramUp = {0, 50, 50, 100, 150, 150, 200, 200, 250, 300};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 100;
                        }
                        break;
                    case 119:
                    case 229:
                        // hồi phục hp,
                        // mp
                        if (option.param > 0) {
                            int[] paramUp = {0, 2, 4, 6, 8, 10, 12, 14, 16, 18};
                            option.param += paramUp[i];
                        } else {
                            option.param -= 10;
                        }
                        break;
                    case 123:
                        int[] giaKham = {800000, 1600000, 2400000, 3200000, 4800000, 7200000, 10800000, 15600000,
                            20100000, 28100000};
                        option.param = giaKham[i];
                        break;
                    default:
                        break;
                }
            }
        }
        p.addItemToBag(item);
    }

    public void setLevel(Char p, int level) {
        long exp = NinjaUtils.getExpFromLevel(level);
        exp -= p.exp;
        p.addExp(exp);
    }

    public void setSkillWithLevel(Char p, int level) {
        if (level > p.level) {
            p.serverMessage("Trình độ chưa đạt yêu cầu để học!");
            return;
        }
        Skill skill = GameData.getInstance().getSkillWithLevel(p.classId, level);
        if (skill != null) {
            if (!p.isHuman) {
                int skillTemplateID = skill.template.id;
                if (skillTemplateID >= 68 && skillTemplateID <= 72) {
                    p.serverMessage("Phân thân không thể học chiêu này.");
                    return;
                }
            }
            for (Skill my : p.vSkill) {
                if (my.template.id == skill.template.id) {
                    p.serverMessage("Chiêu này đã học!");
                    return;
                }
            }
            skill = Converter.getInstance().newSkill(skill);
            p.serverMessage("Học chiêu " + skill.template.name + " thành công.");
            p.vSkill.add(skill);
            if (skill.template.type == Skill.SKILL_AUTO_USE) {
                p.vSupportSkill.add(skill);
                p.setAbility();
            } else if ((skill.template.type == Skill.SKILL_CLICK_USE_ATTACK
                    || skill.template.type == Skill.SKILL_CLICK_LIVE
                    || skill.template.type == Skill.SKILL_CLICK_USE_BUFF
                    || skill.template.type == Skill.SKILL_CLICK_NPC)
                    && (skill.template.maxPoint == 0 || (skill.template.maxPoint > 0 && skill.point > 0))) {

                p.vSkillFight.add(skill);
            }
            p.getService().loadSkill();
        }
    }

    public short[] getSafeMapCoordinate(int mapID) {
        switch (mapID) {
            case 1: return new short[]{193, 384}; // Hirosaki
            case 27: return new short[]{647, 408}; // Haruna
            case 72: return new short[]{1611, 672}; // Ookaza
            case 22: return new short[]{228, 192}; // Làng Tone
            case 10: return new short[]{109, 264}; // Làng Kojin
            case 17: return new short[]{1480, 264}; // Làng Sanzu
            case 32: return new short[]{2502, 384}; // Làng Chài
            case 38: return new short[]{397, 336}; // Làng Chakumi
            case 43: return new short[]{2529, 240}; // Làng Echigo
            case 48: return new short[]{140, 432}; // Làng Oshin
            case 138: return new short[]{611, 312}; // Làng Cổ Fearri
            case 162: return new short[]{583, 408}; // Làng Shiiba
        }
        TileMap tile = MapManager.getInstance().getTileMap(mapID);
        if (tile != null) {
            if (tile.waypoints != null && !tile.waypoints.isEmpty()) {
                for (Waypoint wp : tile.waypoints) {
                    short wx = (short) ((wp.minX + wp.maxX) / 2);
                    short cy = tile.collisionY(wx, wp.minY > 0 ? wp.minY : 0);
                    if (cy > 0 && cy < tile.pxh - 24) {
                        return new short[]{wx, cy};
                    }
                    if (wp.y > 0 && wp.y < tile.pxh) {
                        return new short[]{wx, wp.y};
                    }
                }
            }
            if (tile.npcs != null && !tile.npcs.isEmpty()) {
                Exe_Z.npc.Npc npc = tile.npcs.get(0);
                if (npc != null && npc.cx > 0 && npc.cy > 0) {
                    return new short[]{(short) npc.cx, (short) npc.cy};
                }
            }
            if (tile.monsterCoordinates != null && !tile.monsterCoordinates.isEmpty()) {
                Exe_Z.mob.MobPosition mob = tile.monsterCoordinates.get(0);
                if (mob != null && mob.getX() > 0 && mob.getY() > 0) {
                    return new short[]{mob.getX(), mob.getY()};
                }
            }
        }
        return NinjaUtils.getFirstPosition((short) mapID);
    }

    public void teleportToMap(Char p, int mapID) {
        if (p == null) return;
        if (p.zone != null && p.zone.tilemap.isNotChangeMap()) {
            p.serverDialog("Không thể dịch chuyển từ khu vực này!");
            return;
        }
        Map map = MapManager.getInstance().find(mapID);
        if (map == null) {
            p.serverDialog("Không tìm thấy map ID: " + mapID);
            return;
        }
        p.addCanEnterMap(mapID);
        short[] xy = getSafeMapCoordinate(mapID);
        p.setXY(xy[0], xy[1]);
        p.changeMap(mapID);
        p.serverMessage("Đã dịch chuyển tới: " + map.tilemap.name + " (Map #" + mapID + ")");
    }

    public void toggleAutoTanSat(Char p) {
        p.modAutoTanSat = !p.modAutoTanSat;
        if (p.modAutoTanSat) {
            p.getService().loadActive((byte) 1);
            p.getService().turnOnAuto();
            p.serverMessage("Đã BẬT Auto Tàn Sát Toàn Map!");
        } else {
            p.getService().turnOffAuto();
            p.serverMessage("Đã TẮT Auto Tàn Sát!");
        }
    }

    public void toggleAutoHutDo(Char p) {
        p.modAutoHutDo = !p.modAutoHutDo;
        p.serverMessage(p.modAutoHutDo ? "Đã BẬT Auto Hút Vật Phẩm & Yên Toàn Map!" : "Đã TẮT Auto Hút Vật Phẩm!");
    }

    public void toggleAutoHpMp(Char p) {
        p.modAutoHpMp = !p.modAutoHpMp;
        p.serverMessage(p.modAutoHpMp ? "Đã BẬT Auto Hồi Đầy HP/MP & Tự Hồi Sinh!" : "Đã TẮT Auto HP/MP & Hồi Sinh!");
    }

    public void toggleNoCooldown(Char p) {
        p.modNoCooldown = !p.modNoCooldown;
        p.getService().sendSkillCooldownMod(p.modNoCooldown);
        p.serverMessage(p.modNoCooldown ? "Đã BẬT Không Hồi Chiêu (Đánh Nhanh 0s)!" : "Đã TẮT Không Hồi Chiêu!");
    }

    public void applySpeedMod(Char p, int spd) {
        if (spd <= 0) {
            p.modCustomSpeed = 0;
            p.setAbility();
            p.getService().loadSkill();
            p.getService().updateInfoMe();
            p.serverMessage("Đã khôi phục tốc độ chạy mặc định!");
        } else {
            if (spd > 25) spd = 25;
            p.modCustomSpeed = (byte) spd;
            p.speed = (byte) spd;
            p.getService().loadSkill();
            p.getService().updateInfoMe();
            p.serverMessage("Đã chỉnh Tốc Độ Chạy = " + spd + "!");
        }
    }

    public int learnAllClassSkills(Char p) {
        if (p == null) return 0;
        if (p.classId <= 0) {
            p.serverDialog("Bạn cần vào lớp (Trường Hirosaki / Haruna / Ookaza) trước khi học chiêu môn phái!");
            return 0;
        }
        int learned = 0;
        try {
            Clazz n = GameData.getInstance().findClass((byte) p.classId);
            if (n != null && n.getSkillTemplates() != null) {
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
                    if (skillPoint1 == null) continue;

                    // Chỉ mở khóa những kỹ năng thỏa mãn level hiện tại của nhân vật
                    if (skillPoint1.level > p.level) {
                        continue;
                    }

                    boolean exists = false;
                    for (Skill my : p.vSkill) {
                        if (my != null && my.template != null && my.template.id == tem.id) {
                            exists = true;
                            if (my.point <= 0) {
                                my.point = 1;
                                learned++;
                            }
                            break;
                        }
                    }
                    if (!exists) {
                        Skill newSk = Converter.getInstance().newSkill(skillPoint1);
                        p.addSkill(newSk);
                        learned++;
                    }
                }
            }
            if (p.skillPoint < 100) {
                p.skillPoint = 100;
            }
            p.setAbility();
            p.getService().loadSkill();
            p.getService().updateInfoMe();
            p.saveData();
            p.serverDialog("Đã mở khóa " + learned + " chiêu thức môn phái phù hợp cấp độ " + p.level + " & tặng 100 điểm kỹ năng!");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return learned;
    }

    public void upgradeAllEquippedTo16(Char p) {
        int count = 0;
        for (int i = 0; i < 10; i++) {
            if (p.equipment[i] != null && p.equipment[i].upgrade < 16) {
                int diff = 16 - p.equipment[i].upgrade;
                p.equipment[i].next(diff);
                count++;
            }
        }
        p.setAbility();
        p.setFashion();
        p.getService().updateInfoMe();
        if (p.zone != null) {
            p.zone.getService().updateInfoChar(p);
        }
        p.serverDialog(count > 0 ? ("Đã đập toàn bộ " + count + " trang bị đang mặc lên +16 (Hào Quang Rực Rỡ)!") : "Hãy mặc trang bị (Vũ khí, Áo, Quần, Nón...) lên người trước!");
    }

    public void giveCostumeOrMountItem(Char p, int itemId) {
        if (p.getSlotNull() <= 0) {
            p.warningBagFull();
            return;
        }
        Item item = ItemFactory.getInstance().newItem(itemId);
        item.isLock = false;
        item.expire = -1;
        if (item.template.isTypeMount() && item.options.size() <= 2) {
            Exe_Z.item.Mount m = Converter.getInstance().toMount(item);
            m.randomOptionMount();
            item.options = m.options;
            item.upgrade = 99;
            item.sys = 4;
        } else if (item.options.isEmpty()) {
            Exe_Z.item.Equip eq = Converter.getInstance().toEquip(item);
            eq.randomOption();
            if (eq.options.isEmpty()) {
                eq.options.add(new ItemOption(0, 5000));
                eq.options.add(new ItemOption(1, 5000));
                eq.options.add(new ItemOption(6, 5000));
                eq.options.add(new ItemOption(7, 5000));
                eq.options.add(new ItemOption(87, 3000));
                eq.options.add(new ItemOption(94, 50));
            }
            item.options = eq.options;
        }
        p.addItemToBag(item);
        p.serverMessage("Đã nhận: " + item.template.name + " (Vĩnh viễn)!");
    }

    public void openUIXmap(Char p) {
        p.menus.clear();
        p.menus.add(new Menu(CMDMenu.EXECUTE, "3 Trường Học (Hirosaki, Haruna, Ookaza)", () -> {
            p.menus.clear();
            int[] mids = {1, 27, 72};
            String[] names = {"Trường Hirosaki (Kiếm, Tiêu)", "Trường Haruna (Kunai, Cung)", "Trường Ookaza (Đao, Quạt)"};
            for (int i = 0; i < mids.length; i++) {
                final int mid = mids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i] + " (ID " + mid + ")", () -> teleportToMap(p, mid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "9 Làng (Tone, Kojin -> Oshin & Làng Cổ)", () -> {
            p.menus.clear();
            int[] mids = {22, 10, 17, 32, 38, 43, 48, 138, 162};
            String[] names = {"Làng Tone (Lv 1)", "Làng Kojin (Lv 10)", "Làng Sanzu (Lv 20)", "Làng Chài (Lv 30)", "Làng Chakumi (Lv 40)", "Làng Echigo (Lv 50)", "Làng Oshin (Lv 60)", "Làng Fearri (Làng Cổ VIP)", "Làng Shiiba (Lv 130)"};
            for (int i = 0; i < mids.length; i++) {
                final int mid = mids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i] + " (ID " + mid + ")", () -> teleportToMap(p, mid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Khu Luyện Cấp 1x -> 5x", () -> {
            p.menus.clear();
            int[] mids = {4, 5, 21, 23, 25, 26, 33, 34, 35, 70, 71};
            String[] names = {
                "Rừng Đào Sakura (1x)", "Rừng Trúc Utra (1x)", "Đồi Fumimen (1x-2x)", "Vách Ichidai (2x)",
                "Đồi Kokoro (2x)", "Cánh Đồng Fuki (3x)", "Rừng Moshio (3x)", "Đảo Hebi (4x)",
                "Hang Meiro (4x)", "Thung Lũng Chết (5x)", "Rừng Già (5x)"
            };
            for (int i = 0; i < mids.length; i++) {
                final int mid = mids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i] + " (ID " + mid + ")", () -> teleportToMap(p, mid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Khu Luyện Cấp 6x -> 10x", () -> {
            p.menus.clear();
            int[] mids = {52, 59, 61, 66, 67, 68, 69, 74, 40, 50};
            String[] names = {
                "Rừng Kappa (6x)", "Mũi Hone (6x)", "Cửa Biển Kawaguchi (6x)", "Khe Núi Chorochoro (7x)",
                "Núi Ontake (7x)", "Núi Anzen (8x)", "Vách Ainodake (8x)", "Hang Inoshishi (9x)",
                "Cánh Đồng Hiya (9x)", "Rừng Kanashii (10x)"
            };
            for (int i = 0; i < mids.length; i++) {
                final int mid = mids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i] + " (ID " + mid + ")", () -> teleportToMap(p, mid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Vùng Đất Ma Quỷ & Map VIP 11x - 17x", () -> {
            p.menus.clear();
            int[] mids = {139, 140, 141, 142, 143, 144, 145, 146, 147, 148, 164, 165, 166};
            String[] names = {
                "Quỷ Sơn (11x)", "Sơn Hải Vực (11x)", "Đoạn Sơn (12x)", "Đảo Quỷ (12x)",
                "Sinh Tử Kiều (13x)", "Nhân Duyên Lộ (13x)", "Hoang Trấn (14x)", "Mại Tâm Lộ (14x)",
                "Bát Thú Hoang Lâm (15x)", "Cửu Mộc Hoang Kiều (15x)", "Đảo Bay Nokki (16x)", "Đền Hashi (16x)", "Đền Kaiza (17x)"
            };
            for (int i = 0; i < mids.length; i++) {
                final int mid = mids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i] + " (ID " + mid + ")", () -> teleportToMap(p, mid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Hang Động & Địa Đạo", () -> {
            p.menus.clear();
            int[] mids = {29, 30, 53, 54, 62, 63, 64, 78, 169};
            String[] names = {
                "Hang Aka", "Suối Akagi", "Động Tamatamo", "Đền Harumoto",
                "Hang Chi", "Hang Ha", "Hang Kugyou", "Địa Đạo Chikotoya", "Hang Karasumori"
            };
            for (int i = 0; i < mids.length; i++) {
                final int mid = mids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i] + " (ID " + mid + ")", () -> teleportToMap(p, mid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Nhập ID Map bất kỳ (0 - 176)", () -> {
            p.setInput(new InputDialog(CMDInputDialog.EXECUTE, "Nhập ID Map (0 - 176)", () -> {
                try {
                    teleportToMap(p, p.getInput().intValue());
                } catch (Exception ignored) {
                }
            }));
            p.getService().showInputDialog();
        }));
        p.getService().openUIMenu();
    }

    public void openUITaskMod(Char p) {
        p.menus.clear();
        String curTaskName = p.taskMain != null ? (p.taskMain.template != null ? p.taskMain.template.getName() : ("Nhiệm vụ #" + p.taskId)) : "Chưa nhận nhiệm vụ";
        int curStep = p.taskMain != null ? p.taskMain.index : 0;
        p.menus.add(new Menu(CMDMenu.EXECUTE, "📌 " + curTaskName + " (Bước " + curStep + ")", () -> {
            p.serverDialog("Nhiệm vụ hiện tại: " + curTaskName + "\nID nhiệm vụ: " + p.taskId + "\nBước hiện tại: " + curStep);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "⏭ Bước tiếp theo (Next Step)", () -> {
            if (p.taskMain != null) {
                p.taskNext();
                p.serverMessage("Đã chuyển sang bước tiếp theo!");
            } else {
                p.serverDialog("Bạn chưa nhận nhiệm vụ chính nào!");
            }
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "✅ Hoàn thành nhiệm vụ hiện tại", () -> {
            p.finishCurrentTask();
            p.serverMessage("Đã hoàn thành nhiệm vụ và chuyển sang nhiệm vụ tiếp theo!");
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "📝 Nhập ID nhiệm vụ cần đặt (0 - 42)", () -> {
            p.setInput(new InputDialog(CMDInputDialog.EXECUTE, "Nhập ID nhiệm vụ (0 - 42):", () -> {
                try {
                    int targetId = p.getInput().intValue();
                    if (targetId >= 0 && targetId < 43) {
                        p.setTaskMain(targetId, 0, 0);
                        p.serverMessage("Đã chuyển sang nhiệm vụ ID: " + targetId);
                    } else {
                        p.serverDialog("ID nhiệm vụ không hợp lệ (0 - 42)!");
                    }
                } catch (Exception e) {
                    p.serverDialog("Vui lòng nhập số hợp lệ!");
                }
            }));
            p.getService().showInputDialog();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "⭐ Các mốc nhiệm vụ quan trọng", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Mốc 0: Nhiệm vụ Tân Thủ (Làng Tone)", () -> {
                p.setTaskMain(0, 0, 0);
                p.serverMessage("Đã đặt nhiệm vụ: Tân Thủ (Làng Tone)");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Mốc 9: Tìm hiểu 3 Trường Học (Vào Phái)", () -> {
                p.setTaskMain(9, 0, 0);
                p.serverMessage("Đã đặt nhiệm vụ: Tìm hiểu 3 trường học");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Mốc 10: Bài học đầu tiên (Luyện Cấp)", () -> {
                p.setTaskMain(10, 0, 0);
                p.serverMessage("Đã đặt nhiệm vụ: Bài học đầu tiên");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Mốc 15: Thử thách của thầy hiệu trưởng", () -> {
                p.setTaskMain(15, 0, 0);
                p.serverMessage("Đã đặt nhiệm vụ: Thử thách hiệu trưởng");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Mốc 20: Rèn luyện ý chí", () -> {
                p.setTaskMain(20, 0, 0);
                p.serverMessage("Đã đặt nhiệm vụ: Rèn luyện ý chí");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Mốc 30: Khám phá bí ẩn", () -> {
                p.setTaskMain(30, 0, 0);
                p.serverMessage("Đã đặt nhiệm vụ: Khám phá bí ẩn");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Mốc 42: Hoàn thành toàn bộ nhiệm vụ", () -> {
                p.setTaskMain(42, 0, 0);
                p.serverMessage("Đã đặt nhiệm vụ: Hoàn thành tất cả nhiệm vụ");
            }));
            p.getService().openUIMenu();
        }));
        p.getService().openUIMenu();
    }

    public void openUIShopMod(Char p) {
        p.menus.clear();
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Cửa Hàng Goosho (Kỳ Trân Các)", () -> {
            Exe_Z.store.Store s14 = StoreManager.getInstance().find(StoreManager.TYPE_MISCELLANEOUS);
            if (s14 != null) s14.show(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Shop Thời Trang & Sách Kỹ Năng", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Cửa Hàng Thời Trang", () -> {
                Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_FASHION);
                if (s != null) s.show(p);
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Cửa Hàng Sách Kỹ Năng", () -> {
                Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_BOOK);
                if (s != null) s.show(p);
            }));
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Shop Dược Phẩm & Thức Ăn (HP/MP)", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Dược Phẩm (Bình HP/MP)", () -> {
                Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_POTION);
                if (s != null) s.show(p);
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Thức Ăn (Hồi Phục)", () -> {
                Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_FOOD);
                if (s != null) s.show(p);
            }));
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Kenshinto (Đập Đồ / Luyện Đá / Tách Đồ)", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Nâng Cấp Thường", () -> p.getService().openUI((byte) 11)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Nâng Cấp Bảo Hiểm", () -> p.getService().openUI((byte) 12)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Luyện Đá", () -> p.getService().openUI((byte) 10)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Tách Trang Bị", () -> p.getService().openUI((byte) 13)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Khảm Ngọc", () -> p.getService().openUI((byte) 46)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Luyện Ngọc", () -> p.getService().openUI((byte) 47)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Gọt Ngọc", () -> p.getService().openUI((byte) 48)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Tháo Ngọc", () -> p.getService().openUI((byte) 49)));
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Mở Rương Đồ Từ Xa", () -> {
            p.setCommandBox(Char.RUONG_DO);
            p.getService().openUIBox();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Shop Vũ Khí & Trang Bị", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Cửa Hàng Vũ Khí", () -> {
                Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_WEAPON);
                if (s != null) s.show(p);
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Dây Chuyền / Nhẫn / Ngọc Bội / Bùa", () -> {
                p.menus.clear();
                p.menus.add(new Menu(CMDMenu.EXECUTE, "Dây Chuyền", () -> { Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_NECKLACE); if (s != null) s.show(p); }));
                p.menus.add(new Menu(CMDMenu.EXECUTE, "Nhẫn", () -> { Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_RING); if (s != null) s.show(p); }));
                p.menus.add(new Menu(CMDMenu.EXECUTE, "Ngọc Bội", () -> { Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_PEARL); if (s != null) s.show(p); }));
                p.menus.add(new Menu(CMDMenu.EXECUTE, "Bùa", () -> { Exe_Z.store.Store s = StoreManager.getInstance().find(StoreManager.TYPE_SPELL); if (s != null) s.show(p); }));
                p.getService().openUIMenu();
            }));
            p.getService().openUIMenu();
        }));
        p.getService().openUIMenu();
    }

    public void openUICostumeMountMod(Char p) {
        p.menus.clear();
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Thú Cưỡi VIP (Phượng Hoàng, Bạch Hổ, Kỳ Lân...)", () -> {
            p.menus.clear();
            int[] ids = {830, 850, 1076, 1175, 1250, 798, 802, 803, 804, 776, 777, 523, 524};
            String[] names = {
                "Phượng Hoàng Băng", "Bạch Hổ", "Hoả Kỳ Lân", "Hỏa Sư Vương", "Tà Sát Bạch Hổ",
                "Lân Sư Vũ", "Xích Tử Mã", "Tà Linh Mã", "Phong Thương Mã",
                "Hắc Ngưu", "Kim Ngưu", "Huyết Sắc Hung Lang", "Mô Tô Harley Davidson"
            };
            for (int i = 0; i < ids.length; i++) {
                final int iid = ids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i], () -> giveCostumeOrMountItem(p, iid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Cải Trang Anime (Madara, Naruto, Obito, Akatsuki)", () -> {
            p.menus.clear();
            int[] ids = {1131, 1133, 1132, 1173, 1174, 1093, 1092, 1244, 1243, 613, 614, 615, 616};
            String[] names = {
                "Cải Trang Madara", "Cải Trang Naruto", "Cải Trang Sakura (Mặt nạ)",
                "Cải Trang Obito (Áo)", "Cải Trang Sakura (Áo)",
                "Mặt Nạ Akatsuki (Nam)", "Mặt Nạ Akatsuki (Nữ)",
                "Áo Akatsuki (Nam)", "Áo Akatsuki (Nữ)",
                "Mặt Nạ Jiraiya", "Mặt Nạ Konan", "Mặt Nạ Deidara", "Mặt Nạ Tobi"
            };
            for (int i = 0; i < ids.length; i++) {
                final int iid = ids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i], () -> giveCostumeOrMountItem(p, iid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Cải Trang Thời Trang & Truyền Thuyết", () -> {
            p.menus.clear();
            int[] ids = {820, 542, 541, 594, 796, 795, 805, 806, 1083, 1084, 771, 774, 786, 787};
            String[] names = {
                "Tôn Hành Giả (Tề Thiên)", "Sơn Tinh", "Thủy Tinh", "Thánh Gióng",
                "Nhật Tử Lam Phong", "Thiên Nguyệt Chi Nữ", "Hajiro", "Shiraiji",
                "Áo Ngũ Thân", "Áo Tân Thời", "Jack Hollow", "Ông Già Noel", "Sumimura", "Yukimura"
            };
            for (int i = 0; i < ids.length; i++) {
                final int iid = ids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i], () -> giveCostumeOrMountItem(p, iid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Mặt Nạ Hiệu Ứng (Vô Diện, Shin Ah, Oni...)", () -> {
            p.menus.clear();
            int[] ids = {814, 815, 816, 817, 818, 921, 711, 714, 745};
            String[] names = {
                "Mặt Nạ Shin Ah", "Mặt Nạ Vô Diện", "Mặt Nạ Oni", "Mặt Nạ Kuma", "Mặt Nạ Inu",
                "Khẩu Trang", "Cải Trang Jirai", "Cải Trang Jumito", "Cải Trang Chuột"
            };
            for (int i = 0; i < ids.length; i++) {
                final int iid = ids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i], () -> giveCostumeOrMountItem(p, iid)));
            }
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Thú Nuôi & Pháp Khí (Ứng Long, Thanh Long, Gậy...)", () -> {
            p.menus.clear();
            int[] ids = {851, 1172, 847, 828, 829, 781, 583, 797, 799, 800};
            String[] names = {
                "Pet Ứng Long", "Pet Thanh Long", "Pet Thần Chết", "Pet Bóng Ma", "Pet Yêu Tinh",
                "Pet Boru", "Pet Hỏa Long", "Áo Choàng Hakairo Yoroi", "Gậy Mặt Trăng", "Gậy Trái Tim"
            };
            for (int i = 0; i < ids.length; i++) {
                final int iid = ids[i];
                p.menus.add(new Menu(CMDMenu.EXECUTE, names[i], () -> giveCostumeOrMountItem(p, iid)));
            }
            p.getService().openUIMenu();
        }));
        p.getService().openUIMenu();
    }

    public String getMobNameByTemplate(int templateId) {
        if (templateId < 0) return "Tất Cả Quái";
        try {
            MobTemplate tmpl = MobManager.getInstance().find(templateId);
            if (tmpl != null && tmpl.name != null && !tmpl.name.isEmpty()) {
                return tmpl.name;
            }
        } catch (Exception ignored) {}
        return "Quái #" + templateId;
    }

    public void openMenuChonQuaiTanSat(Char p) {
        if (p == null || p.zone == null) return;
        List<Mob> mobs = p.zone.getMonsters();
        java.util.Map<Integer, Integer> mobCounts = new java.util.LinkedHashMap<>();
        java.util.Map<Integer, String> mobNames = new java.util.HashMap<>();
        for (Mob m : mobs) {
            if (m == null || m.template == null) continue;
            int tid = m.template.id;
            mobCounts.put(tid, mobCounts.getOrDefault(tid, 0) + 1);
            if (!mobNames.containsKey(tid)) {
                mobNames.put(tid, m.template.name);
            }
        }
        p.menus.clear();
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Tất Cả Quái Trong Map (" + mobs.size() + " con)" + (p.modTanSatMobTemplateId == -1 ? " [ĐANG CHỌN]" : ""), () -> {
            p.modTanSatMobTemplateId = -1;
            p.modAutoTanSat = true;
            p.serverMessage("Đã chọn mục tiêu: Tàn sát TẤT CẢ quái trong map!");
            openUIMod(p);
        }));
        if (mobCounts.isEmpty()) {
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Map hiện tại không có quái vật nào!", () -> openUIMod(p)));
            p.getService().openUIMenu();
            return;
        }
        for (java.util.Map.Entry<Integer, Integer> entry : mobCounts.entrySet()) {
            int tid = entry.getKey();
            int count = entry.getValue();
            String name = mobNames.getOrDefault(tid, "Quái #" + tid);
            boolean selected = (p.modTanSatMobTemplateId == tid);
            p.menus.add(new Menu(CMDMenu.EXECUTE, name + " (" + count + " con)" + (selected ? " [ĐANG CHỌN]" : ""), () -> {
                p.modTanSatMobTemplateId = tid;
                p.modAutoTanSat = true;
                p.serverMessage("Đã khóa mục tiêu: Chỉ tàn sát [" + name + "]!");
                openUIMod(p);
            }));
        }
        p.getService().openUIMenu();
    }

    public void openUIMod(Char p) {
        p.menus.clear();
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Tàn Sát: " + (p.modAutoTanSat ? "[ĐANG BẬT]" : "[ĐANG TẮT]"), () -> {
            toggleAutoTanSat(p);
        }));
        String targetName = (p.modTanSatMobTemplateId == -1) ? "Tất Cả Quái" : getMobNameByTemplate(p.modTanSatMobTemplateId);
        p.menus.add(new Menu(CMDMenu.EXECUTE, "🎯 Chọn Quái Tàn Sát (" + targetName + ")", () -> {
            openMenuChonQuaiTanSat(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Hút Vật Phẩm Toàn Map: " + (p.modAutoHutDo ? "[ĐANG BẬT]" : "[ĐANG TẮT]"), () -> {
            toggleAutoHutDo(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Auto HP/MP & Hồi Sinh: " + (p.modAutoHpMp ? "[ĐANG BẬT]" : "[ĐANG TẮT]"), () -> {
            toggleAutoHpMp(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Không Hồi Chiêu (0s): " + (p.modNoCooldown ? "[ĐANG BẬT]" : "[ĐANG TẮT]"), () -> {
            toggleNoCooldown(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "📚 Mở Khóa Full Chiêu Môn Phái Theo Lv", () -> {
            learnAllClassSkills(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "🤖 Quản Lý Bot Server", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "▶ Bật Toàn Bộ Bot Server", () -> {
                BotPlayerManager.getInstance().startAllBots();
                p.serverMessage("Đã kích hoạt toàn bộ Bot vào Server!");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "⏸ Tắt Toàn Bộ Bot Server", () -> {
                BotPlayerManager.getInstance().stopAllBots();
                p.serverMessage("Đã cho toàn bộ Bot nghỉ ngơi!");
            }));
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Hack Giày / Tốc Độ Chạy (" + (p.modCustomSpeed > 0 ? p.modCustomSpeed : p.speed) + ")", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Tốc Độ Mặc Định", () -> applySpeedMod(p, 0)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Tốc Độ 9 (Nhanh)", () -> applySpeedMod(p, 9)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Tốc Độ 12 (Siêu Tốc)", () -> applySpeedMod(p, 12)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Tốc Độ 16 (Tên Lửa)", () -> applySpeedMod(p, 16)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Tốc Độ 20 (Tia Chớp)", () -> applySpeedMod(p, 20)));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Nhập Tốc Độ (1 - 25)", () -> {
                p.setInput(new InputDialog(CMDInputDialog.EXECUTE, "Nhập tốc độ chạy (1 - 25)", () -> {
                    try { applySpeedMod(p, p.getInput().intValue()); } catch (Exception ignored) {}
                }));
                p.getService().showInputDialog();
            }));
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Xmap - Dịch Chuyển Nhanh", () -> {
            openUIXmap(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "📜 Điều Chỉnh Nhiệm Vụ", () -> {
            openUITaskMod(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Mở Shop & Đập Đồ Từ Xa", () -> {
            openUIShopMod(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Nhận Cải Trang & Thú Cưỡi VIP", () -> {
            openUICostumeMountMod(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Buff Bản Thân & Học Full Chiêu", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Nhận 500 Triệu Yên / Xu & 1 Triệu Lượng", () -> {
                p.addYen(500000000);
                p.addCoin(500000000);
                p.addGold(1000000);
                p.serverMessage("Đã cộng 500M Yên, 500M Xu và 1M Lượng!");
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Học Full Chiêu Môn Phái & 200 Điểm Kỹ Năng", () -> {
                learnAllClassSkills(p);
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Đập Full Trang Bị Đang Mặc Lên +16", () -> {
                upgradeAllEquippedTo16(p);
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Đặt Level (1 - 130)", () -> {
                p.setInput(new InputDialog(CMDInputDialog.EXECUTE, "Nhập Level (1 - 130)", () -> {
                    try { setLevel(p, p.getInput().intValue()); } catch (Exception ignored) {}
                }));
                p.getService().showInputDialog();
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Nhận Vật Phẩm Theo ID", () -> {
                p.setInput(new InputDialog(CMDInputDialog.EXECUTE, "Nhập: ID_Item Số_Lượng (VD: 385 1)", () -> {
                    try {
                        String[] parts = p.getInput().getText().trim().split("\\s+");
                        int id = Integer.parseInt(parts[0]);
                        int qty = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
                        Item item = ItemFactory.getInstance().newItem(id);
                        item.setQuantity(qty);
                        p.addItemToBag(item);
                    } catch (Exception e) {
                        p.serverDialog("Lỗi: " + e.getMessage());
                    }
                }));
                p.getService().showInputDialog();
            }));
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Dọn Sạch Hành Trang", () -> {
                p.removeItembag();
                p.serverMessage("Đã dọn sạch hành trang!");
            }));
            p.getService().openUIMenu();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Menu Quản Trị & Vòng Xoay", () -> {
            p.menus.clear();
            p.menus.add(new Menu(CMDMenu.EXECUTE, "Menu Quản Trị Server (Admin)", () -> openUIAdmin(p)));
            p.menus.add(new Menu(CMDMenu.VXMM_1, "Vòng Xoay VIP"));
            p.menus.add(new Menu(CMDMenu.VXMM_2, "Vòng Xoay Thường"));
            p.getService().openUIMenu();
        }));
        p.getService().openUIMenu();
    }

    public void openUIAdmin(Char p) {
        p.menus.clear();
        p.menus.add(new Menu(CMDMenu.EXECUTE, "★ Menu Mod Siêu Cấp ★", () -> {
            openUIMod(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Đi tới Map theo ID", () -> {
            p.setInput(new InputDialog(CMDInputDialog.EXECUTE, "Nhập ID MAP", () -> {
                InputDialog input = p.getInput();
                try {
                    teleportToMap(p, input.intValue());
                } catch (Exception e) {
                    if (!input.isEmpty()) {
                        p.serverDialog(e.getMessage());
                    }
                }
            }));
            p.getService().showInputDialog();
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Thông tin Server", () -> {
            showServerInfo(p);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, p.isModeAdd ? "Tắt Chế Độ Sáng Tạo" : "Bật Chế Độ Sáng Tạo", () -> {
            p.isModeAdd = !p.isModeAdd;
            p.serverDialog(p.isModeAdd
                    ? "Đã BẬT chế độ sáng tạo! Chat: level <lv> | skill <lv> | body lv <lv> up <up> | gem id <id> u <up>"
                    : "Đã TẮT chế độ sáng tạo!");
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Lưu dữ liệu", () -> {
            NinjaUtils.setTimeout(() -> {
                Server.saveAll();
                p.serverDialog("Đã lưu dữ liệu!");
            }, 0);
        }));
        p.menus.add(new Menu(CMDMenu.EXECUTE, "Bảo trì & Lưu DB", () -> {
            NinjaUtils.setTimeout(() -> {
                Server.maintance();
                System.exit(0);
            }, 0);
        }));
        p.getService().openUIMenu();
    }

    public void showServerInfo(Char p) {
        long total, free, used;
        double mb = 1024 * 1024;
        Runtime runtime = Runtime.getRuntime();
        total = runtime.totalMemory();
        free = runtime.freeMemory();
        used = total - free;
        StringBuilder sb = new StringBuilder();
        sb.append("- Số người đang online: ").append(ServerManager.getNumberOnline()).append("\n");
        sb.append("- Memory usage (JVM): ")
                .append(String.format("%.1f/%.1f MB (%d%%)", used / mb, total / mb, (used * 100 / total))).append("\n");
        p.getService().showAlert("Thông tin", sb.toString());
    }

    public boolean process(Char p, String text) {
        String cmd = text.trim().toLowerCase();
        if (cmd.equals("mod") || cmd.equals("m") || cmd.equals("menu")) {
            openUIMod(p);
            return true;
        }
        if (cmd.equals("admin")) {
            if (p.user.isAdmin()) {
                openUIAdmin(p);
            } else {
                openUIMod(p);
            }
            return true;
        }
        if (cmd.equals("ts") || cmd.equals("tansat")) {
            toggleAutoTanSat(p);
            return true;
        }
        if (cmd.equals("quai") || cmd.equals("ts quai") || cmd.equals("mob") || cmd.equals("chonquai")) {
            openMenuChonQuaiTanSat(p);
            return true;
        }
        if (cmd.equals("ts all") || cmd.equals("all quai")) {
            p.modTanSatMobTemplateId = -1;
            p.modAutoTanSat = true;
            p.serverMessage("Đã chọn: Tàn sát TẤT CẢ quái trong map!");
            return true;
        }
        if (cmd.equals("batbot") || cmd.equals("startbot") || cmd.equals("bot on")) {
            BotPlayerManager.getInstance().startAllBots();
            p.serverMessage("Đã bật toàn bộ Bot Server!");
            return true;
        }
        if (cmd.equals("tatbot") || cmd.equals("stopbot") || cmd.equals("bot off")) {
            BotPlayerManager.getInstance().stopAllBots();
            p.serverMessage("Đã tắt toàn bộ Bot Server!");
            return true;
        }
        if (cmd.equals("hut") || cmd.equals("nhat")) {
            toggleAutoHutDo(p);
            return true;
        }
        if (cmd.equals("autohp") || cmd.equals("bt") || cmd.equals("battu")) {
            toggleAutoHpMp(p);
            return true;
        }
        if (cmd.equals("cd") || cmd.equals("nocd")) {
            toggleNoCooldown(p);
            return true;
        }
        if (cmd.equals("xmap")) {
            openUIXmap(p);
            return true;
        }
        if (cmd.equals("nv") || cmd.equals("nhiemvu") || cmd.equals("task")) {
            openUITaskMod(p);
            return true;
        }
        if (cmd.equals("nv next") || cmd.equals("nv buoc") || cmd.equals("nvnext")) {
            if (p.taskMain != null) {
                p.taskNext();
                p.serverMessage("Đã chuyển sang bước tiếp theo!");
            } else {
                p.serverDialog("Bạn chưa nhận nhiệm vụ chính!");
            }
            return true;
        }
        if (cmd.equals("nv xong") || cmd.equals("nv finish") || cmd.equals("nvxong")) {
            p.finishCurrentTask();
            p.serverMessage("Đã hoàn thành nhiệm vụ!");
            return true;
        }
        if (cmd.startsWith("nv ")) {
            try {
                String[] parts = cmd.substring(3).trim().split("\\s+");
                int targetTid = Integer.parseInt(parts[0]);
                int targetStep = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
                p.setTaskMain(targetTid, targetStep, 0);
                p.serverMessage("Đã đặt nhiệm vụ ID: " + targetTid + " (bước " + targetStep + ")");
            } catch (Exception ignored) {
            }
            return true;
        }
        if (cmd.startsWith("map ")) {
            try {
                int mid = Integer.parseInt(cmd.substring(4).trim());
                teleportToMap(p, mid);
            } catch (Exception ignored) {
            }
            return true;
        }
        if (cmd.startsWith("s ") || cmd.startsWith("speed ")) {
            try {
                String[] parts = cmd.split("\\s+");
                applySpeedMod(p, Integer.parseInt(parts[1]));
            } catch (Exception ignored) {
            }
            return true;
        }
        if (cmd.equals("shop")) {
            openUIShopMod(p);
            return true;
        }
        if (cmd.equals("ct") || cmd.equals("caitrang") || cmd.equals("thucuoi")) {
            openUICostumeMountMod(p);
            return true;
        }
        if (cmd.equals("up16")) {
            upgradeAllEquippedTo16(p);
            return true;
        }
        if (cmd.equals("fullskill")) {
            learnAllClassSkills(p);
            return true;
        }
        if (cmd.equals("xoaht") || cmd.equals("delbag")) {
            p.removeItembag();
            p.serverMessage("Đã dọn sạch hành trang!");
            return true;
        }
        if (cmd.equals("toado")) {
            p.zone.getService().chat(p.id, "map: " + p.mapId + " (" + p.zone.tilemap.name + ") x: " + p.x + " y: " + p.y);
            return true;
        }
        if (cmd.equals("tls") && p.user.isAdmin()) {
            MapManager.getInstance().talentShow.showMenu(p);
            return true;
        }
        if (p.isModeAdd || p.user.isAdmin()) {
            String[] args = text.split(" ");
            if (args[0].equals("body")) {
                addEquipment(p, args);
                return true;
            }
            if (args[0].equals("gem")) {
                addGem(p, args);
                return true;
            }
            if (args.length == 2 && args[0].equals("level")) {
                int level = Integer.parseInt(args[1]);
                setLevel(p, level);
                return true;
            }
            if (args.length == 2 && args[0].equals("skill")) {
                int level = Integer.parseInt(args[1]);
                setSkillWithLevel(p, level);
                return true;
            }
        }
        return false;
    }
}
