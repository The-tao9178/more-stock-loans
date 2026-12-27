package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.MarketEvent;
import cn.blockforge.generated.morestockloans.market.MarketEvents;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 报纸上的「新闻图片」：全是代码画的，不用任何图片文件。
 *
 * <p>真报纸每一版都配一张照片，这里照那个路子来：
 * <ol>
 *   <li><b>相框</b>：黑细边 + 微微发黄的相纸底，像一张贴上去的新闻照片；</li>
 *   <li><b>画面</b>：按这条新闻的类别选一个场景——人事新闻是西装剪影、产品新闻是厂房、
 *       财务新闻是K线、公关新闻是喇叭、玄学/意外是地球仪；再按公司行业上一个色；</li>
 *   <li><b>网点</b>：叠几道半透明的横纹，模拟印刷网点和油墨深浅；</li>
 *   <li><b>说明</b>：底部一条红色说明栏，写「哪家公司 · CEO 是谁」，和真报纸的图片说明一样。</li>
 * </ol>
 *
 * <p>为什么不上图片素材：公司是随机生成、随时上市退市的，事件也有几十条，
 * 不可能为每一种组合准备图；用代码画，任何新组合都画得出来，同一个事件画出来也永远一样，
 * 而且整张报纸一个字节的图片资源都不占。
 *
 * <p>绘制量很小（每张图几十个矩形），只在打开报纸时每帧画一次，不会卡。
 */
public final class NewsIllustration {
    /** 相框边的墨色。 */
    private static final int FRAME = 0xFF2A2620;
    /** 相纸底色（比版面纸再深一点点，像洗出来的照片）。 */
    private static final int PHOTO_BG = 0xFFE8DFCB;
    /** 网点/阴影的墨。 */
    private static final int SHADE = 0x22000000;
    /** 说明栏的纸色文字。 */
    private static final int CAPTION_TEXT = 0xFFFBF6EA;

    private NewsIllustration() {
    }

    /** 画面类型。 */
    private enum Scene {
        PORTRAIT, FACTORY, CRATES, CHART, MEGAPHONE, GLOBE, BUILDING, TOWER,
        /** 握手：收购、并购、战略投资、联名合作。 */
        HANDSHAKE,
        /** 法槌：监管调查、罚单、诉讼、退市警告。 */
        GAVEL,
        /** 烧瓶：技术研发、专利、医药实验。 */
        LAB,
        /** 货车：供应链、物流、原材料。 */
        TRUCK,
        /** 火箭：挂牌上市、重新上市、暴涨风口。 */
        ROCKET,
        /** 钱堆：分红、回购、现金、奖金。 */
        MONEY,
        /** 人群：股民、资金动向、市场情绪、董事会。 */
        CROWD,
        /** 老式电话/相机：爆料、热点话题、舆情。 */
        PAPER,
        /** 奖杯：股权激励、评级上调、拿到荣誉。 */
        TROPHY,
        /** 灯泡/聚光灯：低息融资、走红出圈、政策点亮。 */
        LIGHT,
        /** 旗帜：政策名单、绿色能源补贴、板块风口。 */
        FLAG,
        /** 货轮：海外大单、出口、航运。 */
        SHIP,
        /** 盾牌：政府扶持、合规保护、托底。 */
        SHIELD,
        /** 打脸：专家说泡沫，行情继续涨。 */
        SLAP,
        /** 王冠：买下全部股份、超级成就、举牌控盘。 */
        CROWN,
        /** 银行/钱袋：大额贷款、举债入市。 */
        BANK,
        /** 抛售：大股东清仓、资金出逃。 */
        DUMP,
        /** 庆功/颁奖：获奖、表彰、新纪录。 */
        PARTY,
        /** 店铺/门店：零售、餐饮、签约大单。 */
        SHOP,
        /** 汽车：新车上市、订单、交通相关。 */
        CAR,
        /** 飞机：航线、航空、准点率。 */
        PLANE,
        /** 房子：新盘、地产、预售。 */
        HOUSE,
        /** 一碗热汤：餐饮、招牌菜、食堂。 */
        BOWL,
        /** 麦穗：粮食、棉花、农业原料。 */
        WHEAT,
        /** 书本：课程、教材、出版。 */
        BOOK,
        /** 胶囊药丸：新药、医疗。 */
        PILL,
        /** 胶片：影视、节目、票房。 */
        FILM,
        /** 火焰：火灾、事故、停产。 */
        FIRE,
        /** 钥匙：授信、贷款、门禁、掌控。 */
        KEY,
        /** 服务器机柜：数据中心、芯片、算力。 */
        SERVER,
        /** 天平：监管、审判、资金对账。 */
        SCALES,
        /** 放大镜 + 报告：做空狙击、尽职调查、查账。 */
        SEARCH,
        /** 价签：价格战、降价、成本与大促。 */
        TAG,
        /** 安全帽 + 警戒条：产线事故、召回、停产自查。 */
        HELMET,
        /** 礼盒：新品发售、年度发布、订单新高。 */
        GIFT,
        /** 座机电话 + 声波：客服被打爆、电话被打成热线。 */
        CALL,
        /** 便签 + 铅笔：招聘启事、公告、说明书印错。 */
        MEMO,
        /** 空椅子：CEO 空缺、交接空档、元老退休。 */
        CHAIR,
        /** 闪电 + 雷云：雷击、断电、突如其来的事故。 */
        BOLT,
        /** 发财树：风水、玄学、摆件镇场。 */
        TREE,
        /** 竖屏手机 + 播放键：直播带货、官方账号走红。 */
        LIVE,
        /** 舞台灯光 + 麦克风：年会演唱会、发布会。 */
        STAGE,
        /** 办公桌 + 一排屏幕：老板盯盘、办公室日常。 */
        DESK,
        /** 裂开的挂锁：安全漏洞、数据泄露、信息被窃。 */
        LOCK,
        /** 向下柱状图 + 红箭头：业绩预警、大股东减持。 */
        DROP
    }

    /**
     * 画一张新闻图片。
     *
     * @param x,y   左上角（设计坐标）
     * @param w,h   宽高
     * @param eventId 事件 id：决定画什么场景
     * @param sectorId 行业：决定配色
     * @param caption 图片说明（底部红条里那行字，画不下会截断）
     * @param stamp   右上角盖的章（「独家」「追踪」这种），空串就不盖
     */
    public static void draw(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                            String eventId, String sectorId, String caption, String stamp) {
        if (w < 16 || h < 16) {
            return;
        }
        int accent = accentOf(sectorId);
        Scene scene = sceneOf(eventId, sectorId);

        // 相框 + 相纸
        graphics.fill(x, y, x + w, y + h, FRAME);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, PHOTO_BG);

        // 画面区：底部留 9 像素给说明栏
        int innerX = x + 3;
        int innerY = y + 3;
        int innerW = w - 6;
        int innerH = h - 12;
        if (innerW < 8 || innerH < 8) {
            return;
        }
        drawSky(graphics, innerX, innerY, innerW, innerH, accent);
        switch (scene) {
            case PORTRAIT -> drawPortrait(graphics, innerX, innerY, innerW, innerH, accent);
            case FACTORY -> drawFactory(graphics, innerX, innerY, innerW, innerH, accent);
            case CRATES -> drawCrates(graphics, innerX, innerY, innerW, innerH, accent);
            case CHART -> drawChart(graphics, innerX, innerY, innerW, innerH, accent);
            case MEGAPHONE -> drawMegaphone(graphics, innerX, innerY, innerW, innerH, accent);
            case GLOBE -> drawGlobe(graphics, innerX, innerY, innerW, innerH, accent);
            case BUILDING -> drawBuilding(graphics, innerX, innerY, innerW, innerH, accent);
            case TOWER -> drawTower(graphics, innerX, innerY, innerW, innerH, accent);
            case HANDSHAKE -> drawHandshake(graphics, innerX, innerY, innerW, innerH, accent);
            case GAVEL -> drawGavel(graphics, innerX, innerY, innerW, innerH, accent);
            case LAB -> drawLab(graphics, innerX, innerY, innerW, innerH, accent);
            case TRUCK -> drawTruck(graphics, innerX, innerY, innerW, innerH, accent);
            case ROCKET -> drawRocket(graphics, innerX, innerY, innerW, innerH, accent);
            case MONEY -> drawMoney(graphics, innerX, innerY, innerW, innerH, accent);
            case CROWD -> drawCrowd(graphics, innerX, innerY, innerW, innerH, accent);
            case PAPER -> drawPaper(graphics, innerX, innerY, innerW, innerH, accent);
            case TROPHY -> drawTrophy(graphics, innerX, innerY, innerW, innerH, accent);
            case LIGHT -> drawLight(graphics, innerX, innerY, innerW, innerH, accent);
            case FLAG -> drawFlag(graphics, innerX, innerY, innerW, innerH, accent);
            case SHIP -> drawShip(graphics, innerX, innerY, innerW, innerH, accent);
            case SHIELD -> drawShield(graphics, innerX, innerY, innerW, innerH, accent);
            case SLAP -> drawSlap(graphics, innerX, innerY, innerW, innerH, accent);
            case CROWN -> drawCrown(graphics, innerX, innerY, innerW, innerH, accent);
            case BANK -> drawBank(graphics, innerX, innerY, innerW, innerH, accent);
            case DUMP -> drawDump(graphics, innerX, innerY, innerW, innerH, accent);
            case PARTY -> drawParty(graphics, innerX, innerY, innerW, innerH, accent);
            case SHOP -> drawShop(graphics, innerX, innerY, innerW, innerH, accent);
            case CAR -> drawCar(graphics, innerX, innerY, innerW, innerH, accent);
            case PLANE -> drawPlane(graphics, innerX, innerY, innerW, innerH, accent);
            case HOUSE -> drawHouse(graphics, innerX, innerY, innerW, innerH, accent);
            case BOWL -> drawBowl(graphics, innerX, innerY, innerW, innerH, accent);
            case WHEAT -> drawWheat(graphics, innerX, innerY, innerW, innerH, accent);
            case BOOK -> drawBook(graphics, innerX, innerY, innerW, innerH, accent);
            case PILL -> drawPill(graphics, innerX, innerY, innerW, innerH, accent);
            case FILM -> drawFilm(graphics, innerX, innerY, innerW, innerH, accent);
            case FIRE -> drawFire(graphics, innerX, innerY, innerW, innerH, accent);
            case KEY -> drawKey(graphics, innerX, innerY, innerW, innerH, accent);
            case SERVER -> drawServer(graphics, innerX, innerY, innerW, innerH, accent);
            case SCALES -> drawScales(graphics, innerX, innerY, innerW, innerH, accent);
            case SEARCH -> drawSearch(graphics, innerX, innerY, innerW, innerH, accent);
            case TAG -> drawTag(graphics, innerX, innerY, innerW, innerH, accent);
            case HELMET -> drawHelmet(graphics, innerX, innerY, innerW, innerH, accent);
            case GIFT -> drawGift(graphics, innerX, innerY, innerW, innerH, accent);
            case CALL -> drawCall(graphics, innerX, innerY, innerW, innerH, accent);
            case MEMO -> drawMemo(graphics, innerX, innerY, innerW, innerH, accent);
            case CHAIR -> drawChair(graphics, innerX, innerY, innerW, innerH, accent);
            case BOLT -> drawBolt(graphics, innerX, innerY, innerW, innerH, accent);
            case TREE -> drawTree(graphics, innerX, innerY, innerW, innerH, accent);
            case LIVE -> drawLive(graphics, innerX, innerY, innerW, innerH, accent);
            case STAGE -> drawStage(graphics, innerX, innerY, innerW, innerH, accent);
            case DESK -> drawDesk(graphics, innerX, innerY, innerW, innerH, accent);
            case LOCK -> drawLock(graphics, innerX, innerY, innerW, innerH, accent);
            case DROP -> drawDrop(graphics, innerX, innerY, innerW, innerH, accent);
            default -> drawChart(graphics, innerX, innerY, innerW, innerH, accent);
        }
        // 印刷网点：几道半透明横纹，照片看起来才是印上去的
        for (int line = innerY + 1; line < innerY + innerH; line += 3) {
            graphics.fill(innerX, line, innerX + innerW, line + 1, SHADE);
        }
        // 四角压暗一点，像老照片
        graphics.fill(innerX, innerY, innerX + innerW, innerY + 1, SHADE);
        graphics.fill(innerX, innerY + innerH - 1, innerX + innerW, innerY + innerH, SHADE);

        // 说明栏
        int captionTop = y + h - 9;
        graphics.fill(x + 1, captionTop, x + w - 1, y + h - 1, accent);
        if (caption != null && !caption.isEmpty() && font != null) {
            String text = font.width(caption) > w - 6 ? font.plainSubstrByWidth(caption, w - 10) + "\u2026" : caption;
            graphics.drawString(font, text, x + (w - font.width(text)) / 2, captionTop + 1, CAPTION_TEXT, false);
        }
        // 右上角盖章
        if (stamp != null && !stamp.isEmpty() && font != null) {
            int stampW = font.width(stamp) + 6;
            int stampX = x + w - stampW - 3;
            graphics.fill(stampX, y + 3, stampX + stampW, y + 13, 0xCCB03024);
            graphics.drawString(font, stamp, stampX + 3, y + 5, 0xFFFBF6EA, false);
        }
    }

    // ------------------------------------------------------------------ 画面

    /** 背景天空/底色：上半浅、下半深，像有光。 */
    private static void drawSky(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        graphics.fill(x, y, x + w, y + h, mix(accent, 0xFFFFFFFF, 0.82F));
        graphics.fill(x, y + h / 2, x + w, y + h, mix(accent, 0xFF000000, 0.22F));
    }

    /** 人事新闻：一位西装革履的剪影（就是新闻里说的那位 CEO）。 */
    private static void drawPortrait(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int centerX = x + w / 2;
        int head = Math.min(w / 4, h / 3);
        int headY = y + h / 5;
        int dark = mix(accent, 0xFF000000, 0.55F);
        // 肩
        int shoulderTop = headY + head + 2;
        int shoulderW = Math.min(w - 8, head * 3);
        graphics.fill(centerX - shoulderW / 2, shoulderTop, centerX + shoulderW / 2, y + h, dark);
        graphics.fill(centerX - 2, shoulderTop, centerX + 2, shoulderTop + 6, mix(accent, 0xFFFFFFFF, 0.6F));
        // 头
        graphics.fill(centerX - head / 2, headY, centerX + head / 2, headY + head, dark);
        graphics.fill(centerX - head / 2, headY, centerX + head / 2, headY + head / 4 + 1, mix(dark, 0xFF000000, 0.4F));
        // 领带
        graphics.fill(centerX - 1, shoulderTop + 4, centerX + 1, shoulderTop + 12, 0xFFB03024);
    }

    /** 产品/生产新闻：厂房 + 烟囱 + 烟。 */
    private static void drawFactory(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int baseY = y + h - 2;
        int bodyTop = y + h / 2;
        graphics.fill(x + 2, bodyTop, x + w - 2, baseY, dark);
        // 锯齿屋顶
        int teeth = Math.max(2, w / 14);
        int toothW = (w - 4) / teeth;
        for (int i = 0; i < teeth; i++) {
            int left = x + 2 + i * toothW;
            graphics.fill(left, bodyTop - 4, left + toothW / 2, bodyTop, mix(dark, 0xFF000000, 0.25F));
        }
        // 烟囱 + 烟
        int chimneyX = x + w / 3;
        graphics.fill(chimneyX, y + h / 6, chimneyX + 4, bodyTop, mix(dark, 0xFF000000, 0.35F));
        graphics.fill(chimneyX - 1, y + h / 6 - 2, chimneyX + 5, y + h / 6, dark);
        graphics.fill(chimneyX + 1, y + h / 6 - 6, chimneyX + 4, y + h / 6 - 3, 0x55FFFFFF);
        graphics.fill(chimneyX + 3, y + h / 6 - 9, chimneyX + 6, y + h / 6 - 6, 0x33FFFFFF);
        // 窗
        for (int wx = x + 5; wx + 3 < x + w - 4; wx += 6) {
            graphics.fill(wx, bodyTop + 3, wx + 2, bodyTop + 6, 0x88FFFFFF);
        }
    }

    /** 物流/食品新闻：堆起来的货箱。 */
    private static void drawCrates(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int box = Math.min((w - 8) / 3, (h - 6) / 2);
        box = Math.max(4, box);
        int baseX = x + (w - box * 3) / 2;
        int baseY = y + h - 2;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 3; col++) {
                if (row == 1 && col == 1) {
                    continue;
                }
                int bx = baseX + col * box;
                int by = baseY - (row + 1) * box;
                graphics.fill(bx, by, bx + box - 1, by + box - 1, dark);
                graphics.fill(bx, by, bx + box - 1, by + 1, mix(dark, 0xFFFFFFFF, 0.35F));
                graphics.fill(bx, by + box / 2 - 1, bx + box - 1, by + box / 2, 0x66000000);
            }
        }
    }

    /** 财务新闻：K线 + 一根上扬的均线。 */
    private static void drawChart(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        // 涨跌色跟着玩家在设置里选的颜色走（见 NewsColors）
        int up = NewsColors.up();
        int down = NewsColors.down();
        int count = Math.max(3, Math.min(9, (w - 6) / 6));
        int slot = (w - 6) / count;
        long seed = (long) w * 31L + h;
        for (int i = 0; i < count; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int wobble = (int) ((seed >>> 40) % 100L);
            int bodyH = Math.max(3, (h - 10) * (25 + wobble % 55) / 100);
            int bodyY = y + 4 + (h - 10 - bodyH) * (wobble % 100) / 100;
            int bx = x + 4 + i * slot;
            int color = wobble % 3 == 0 ? down : up;
            graphics.fill(bx + slot / 2, Math.max(y + 2, bodyY - 3), bx + slot / 2 + 1, bodyY + bodyH + 3,
                    mix(color, 0xFF000000, 0.5F));
            graphics.fill(bx + 1, bodyY, bx + Math.max(2, slot - 2), bodyY + bodyH, color);
        }
        // 上扬的均线
        int lastY = y + h - 6;
        for (int i = 0; i < count; i++) {
            int lineY = y + h - 6 - (h - 12) * i / Math.max(1, count - 1);
            graphics.fill(x + 4 + i * slot, lineY, x + 4 + (i + 1) * slot, lineY + 1, mix(accent, 0xFF000000, 0.15F));
            lastY = lineY;
        }
        graphics.fill(x + w - 6, lastY - 1, x + w - 3, lastY + 2, accent);
    }

    /** 公关新闻：一只喇叭 + 声浪。 */
    private static void drawMegaphone(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.4F);
        int midY = y + h / 2;
        int spread = Math.min(w / 2, h / 2);
        // 锥形：一层层叠加的小矩形，做出喇叭的形状
        for (int i = 0; i < spread; i++) {
            int half = 1 + (spread - i) / 2;
            int left = x + 4 + i;
            graphics.fill(left, midY - half, left + 1, midY + half, i % 2 == 0 ? dark : mix(dark, accent, 0.4F));
        }
        // 手柄
        graphics.fill(x + 3, midY - 2, x + 6, midY + 4, mix(dark, 0xFF000000, 0.5F));
        // 声浪
        for (int ring = 1; ring <= 3; ring++) {
            int ringX = x + 6 + spread + ring * 3;
            if (ringX >= x + w - 1) {
                break;
            }
            int span = 2 + ring * 2;
            graphics.fill(ringX, midY - span, ringX + 1, midY - span + 2, dark);
            graphics.fill(ringX, midY + span - 2, ringX + 1, midY + span, dark);
            graphics.fill(ringX, midY - 1, ringX + 1, midY + 1, dark);
        }
    }

    /** 玄学/意外新闻：地球仪。 */
    private static void drawGlobe(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.35F);
        int radius = Math.max(4, Math.min(w, h) / 3);
        int cx = x + w / 2;
        int cy = y + h / 2;
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.sqrt((double) (radius * radius - dy * dy));
            graphics.fill(cx - half, cy + dy, cx + half, cy + dy + 1, dark);
        }
        for (int dy = -radius; dy <= radius; dy += 3) {
            int half = (int) Math.sqrt(Math.max(0, radius * radius - dy * dy));
            graphics.fill(cx - half, cy + dy, cx + half, cy + dy + 1, 0x33000000);
        }
        graphics.fill(cx - 1, cy - radius, cx + 1, cy + radius, 0x44000000);
        graphics.fill(cx - radius - 2, cy + radius + 2, cx + radius + 2, cy + radius + 3, 0x55000000);
    }

    /** 房地产/上市：一栋有窗的楼。 */
    private static void drawBuilding(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int towerW = Math.max(8, w / 3);
        int towerX = x + (w - towerW) / 2;
        graphics.fill(towerX, y + 4, towerX + towerW, y + h - 1, dark);
        graphics.fill(towerX, y + 4, towerX + towerW, y + 6, mix(dark, 0xFFFFFFFF, 0.3F));
        for (int wy = y + 8; wy + 3 < y + h - 2; wy += 5) {
            for (int wx = towerX + 2; wx + 2 < towerX + towerW - 2; wx += 4) {
                graphics.fill(wx, wy, wx + 2, wy + 3, 0x99FFFFFF);
            }
        }
        // 旁边两栋矮一点的
        graphics.fill(x + 2, y + h / 2, x + 2 + towerW / 2, y + h - 1, mix(dark, 0xFF000000, 0.2F));
        graphics.fill(x + w - 2 - towerW / 2, y + h / 2 + 2, x + w - 2, y + h - 1, mix(dark, 0xFF000000, 0.2F));
    }

    /** 通信/科技：一座信号塔。 */
    private static void drawTower(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.4F);
        int cx = x + w / 2;
        int top = y + 4;
        int baseY = y + h - 1;
        for (int i = 0; i < baseY - top; i++) {
            int half = Math.max(1, i / 3);
            graphics.fill(cx - half, baseY - i, cx - half + 1, baseY - i + 1, dark);
            graphics.fill(cx + half - 1, baseY - i, cx + half, baseY - i + 1, dark);
        }
        graphics.fill(cx - 1, top, cx + 1, top + 2, 0xFFB03024);
        for (int ring = 1; ring <= 3; ring++) {
            int ringY = top + ring * 4;
            if (ringY > baseY) {
                break;
            }
            graphics.fill(cx - ring * 3, ringY, cx + ring * 3, ringY + 1, 0x44000000);
        }
    }

    /** 收购/合作：两只握在一起的手。 */
    private static void drawHandshake(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int midY = y + h / 2;
        int arm = Math.max(4, w / 4);
        // 左手臂 + 右手臂
        graphics.fill(x + 2, midY - 3, x + 2 + arm, midY + 3, mix(accent, 0xFF000000, 0.25F));
        graphics.fill(x + w - 2 - arm, midY - 3, x + w - 2, midY + 3, mix(accent, 0xFF000000, 0.25F));
        // 中间的握拳
        graphics.fill(x + w / 2 - arm / 2, midY - 5, x + w / 2 + arm / 2, midY + 6, dark);
        graphics.fill(x + w / 2 - arm / 2, midY - 5, x + w / 2 + arm / 2, midY - 3, mix(dark, 0xFFFFFFFF, 0.35F));
        for (int i = -1; i <= 1; i++) {
            graphics.fill(x + w / 2 + i * 3, midY - 1, x + w / 2 + i * 3 + 1, midY + 5, 0x55000000);
        }
        // 上方的闪光，表示谈成了
        int sparkX = x + w / 2;
        int sparkY = y + h / 5;
        graphics.fill(sparkX - 4, sparkY, sparkX + 5, sparkY + 1, 0xFFF0C24B);
        graphics.fill(sparkX, sparkY - 4, sparkX + 1, sparkY + 5, 0xFFF0C24B);
    }

    /** 监管/诉讼：一把木槌砸在底座上。 */
    private static void drawGavel(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int baseY = y + h - 4;
        int cx = x + w / 2;
        // 底座
        graphics.fill(cx - w / 4, baseY, cx + w / 4, baseY + 3, dark);
        graphics.fill(cx - w / 4 + 2, baseY - 2, cx + w / 4 - 2, baseY, mix(dark, 0xFFFFFFFF, 0.25F));
        // 手柄（斜的：一层层错位）
        int handleLen = Math.max(6, h / 2);
        for (int i = 0; i < handleLen; i++) {
            graphics.fill(cx + i / 2 - 2, baseY - 6 - i, cx + i / 2, baseY - 4 - i, mix(dark, 0xFFFFFFFF, 0.3F));
        }
        // 槌头
        int headX = cx - w / 6;
        int headY = baseY - 6 - handleLen;
        graphics.fill(headX, headY - 4, headX + Math.max(8, w / 4), headY + 4, dark);
        graphics.fill(headX, headY - 4, headX + Math.max(8, w / 4), headY - 2, mix(dark, 0xFFFFFFFF, 0.35F));
    }

    /** 研发：一只烧瓶 + 冒泡的药水。 */
    private static void drawLab(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int cx = x + w / 2;
        int neckY = y + h / 4;
        int bodyTop = y + h / 2;
        int bodyBottom = y + h - 4;
        // 瓶颈
        graphics.fill(cx - 2, neckY, cx + 2, bodyTop, mix(dark, 0xFFFFFFFF, 0.15F));
        // 瓶身（逐层加宽的三角形）
        for (int row = 0; row < bodyBottom - bodyTop; row++) {
            int half = 2 + row / 2;
            graphics.fill(cx - half, bodyTop + row, cx + half, bodyTop + row + 1,
                    row < (bodyBottom - bodyTop) / 2 ? mix(dark, 0xFFFFFFFF, 0.2F) : accent);
        }
        // 气泡
        for (int i = 0; i < 3; i++) {
            int bubbleY = bodyTop + 3 + i * 3;
            graphics.fill(cx - 2 + i * 2, bubbleY, cx - 1 + i * 2, bubbleY + 2, 0xCCFFFFFF);
        }
        // 滴管
        graphics.fill(x + 4, y + 3, x + 5, y + h / 2, dark);
        graphics.fill(x + 2, y + 2, x + 7, y + 4, dark);
    }

    /** 物流/供应链：一辆装满货的卡车。 */
    private static void drawTruck(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int wheelY = y + h - 6;
        int bodyTop = y + h / 3;
        // 货厢
        graphics.fill(x + 3, bodyTop, x + w - w / 3, wheelY - 2, dark);
        graphics.fill(x + 3, bodyTop, x + w - w / 3, bodyTop + 1, mix(dark, 0xFFFFFFFF, 0.35F));
        for (int sx = x + 6; sx + 2 < x + w - w / 3 - 2; sx += 6) {
            graphics.fill(sx, bodyTop + 3, sx + 3, wheelY - 5, 0x33FFFFFF);
        }
        // 车头
        int cabX = x + w - w / 3;
        graphics.fill(cabX, bodyTop + 3, x + w - 3, wheelY - 2, mix(dark, 0xFFFFFFFF, 0.12F));
        graphics.fill(cabX + 2, bodyTop + 5, x + w - 6, bodyTop + 9, 0x88FFFFFF);
        // 车轮
        for (int wx : new int[] {x + w / 5, x + w / 2, x + w - w / 4}) {
            graphics.fill(wx, wheelY - 1, wx + 5, wheelY + 4, 0xFF2A2620);
            graphics.fill(wx + 2, wheelY + 1, wx + 3, wheelY + 2, 0xFFCFC6B0);
        }
        // 尾气
        graphics.fill(x + 1, bodyTop + 4, x + 3, bodyTop + 6, 0x55FFFFFF);
    }

    /** 上市/暴涨：一枚喷着火的火箭。 */
    private static void drawRocket(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.35F);
        int cx = x + w / 2;
        int top = y + 3;
        int bottom = y + h - 6;
        // 箭体（上细下粗）
        for (int row = 0; row < bottom - top; row++) {
            int half = 1 + row / 4;
            graphics.fill(cx - half, top + row, cx + half, top + row + 1,
                    row < 4 ? 0xFFB03024 : dark);
        }
        // 尾翼
        int finY = bottom - 6;
        graphics.fill(cx - 6, finY, cx - 3, bottom, dark);
        graphics.fill(cx + 3, finY, cx + 6, bottom, dark);
        // 舷窗
        graphics.fill(cx - 1, top + 6, cx + 1, top + 9, 0xFFFBF6EA);
        // 火焰
        for (int i = 0; i < 6; i++) {
            int half = Math.max(1, 3 - i / 2);
            graphics.fill(cx - half, bottom + i, cx + half, bottom + i + 1,
                    i < 2 ? 0xFFF0C24B : 0xFFE06A1F);
        }
        // 星星
        graphics.fill(x + 3, y + 4, x + 4, y + 5, 0x99FFFFFF);
        graphics.fill(x + w - 4, y + 8, x + w - 3, y + 9, 0x99FFFFFF);
    }

    /** 现金/分红/回购：一叠钞票 + 硬币。 */
    private static void drawMoney(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int baseY = y + h - 3;
        // 三张叠起来的钞
        for (int i = 0; i < 3; i++) {
            int top = baseY - 6 - i * 4;
            int left = x + 4 + i * 2;
            graphics.fill(left, top, x + w - 4 - i * 2, top + 4, mix(dark, 0xFF6FBF7A, 0.55F + i * 0.1F));
            graphics.fill(left + 2, top + 1, left + 4, top + 3, 0xCCFFFFFF);
        }
        // 硬币
        int coinR = Math.max(2, Math.min(w, h) / 8);
        int coinX = x + w - 4 - coinR;
        int coinY = y + h / 4;
        for (int dy = -coinR; dy <= coinR; dy++) {
            int half = (int) Math.sqrt(Math.max(0, coinR * coinR - dy * dy));
            graphics.fill(coinX - half, coinY + dy, coinX + half, coinY + dy + 1, 0xFFE0B23A);
        }
        graphics.fill(coinX - 1, coinY - 1, coinX + 1, coinY + 2, 0x66FFFFFF);
        // 向上箭头
        for (int i = 0; i < 5; i++) {
            graphics.fill(x + 4 + i, y + h / 3 - i, x + 7 + i, y + h / 3 - i + 2, 0xFF6FBF7A);
        }
    }

    /** 市场情绪/股民/董事会：一群人的剪影。 */
    private static void drawCrowd(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int baseY = y + h - 1;
        int figures = Math.max(3, Math.min(6, w / 9));
        int slot = w / figures;
        for (int i = 0; i < figures; i++) {
            int cx = x + slot * i + slot / 2;
            int top = y + h / 3 + (i % 2) * 4;
            int headR = Math.max(2, slot / 5);
            // 头
            graphics.fill(cx - headR, top, cx + headR, top + headR * 2, dark);
            // 肩
            graphics.fill(cx - headR - 1, top + headR * 2, cx + headR + 1, baseY, mix(dark, 0xFF000000, 0.15F));
            // 举起的手
            if (i % 3 == 0) {
                graphics.fill(cx + headR, top + headR * 2 - 4, cx + headR + 1, top + headR * 2, dark);
            }
        }
        // 头顶的感叹/气泡，显得很热闹
        for (int i = 0; i < 3; i++) {
            int bx = x + w / 4 + i * (w / 4);
            graphics.fill(bx, y + 4, bx + 5, y + 8, 0xCCFBF6EA);
            graphics.fill(bx + 2, y + 8, bx + 3, y + 10, 0xCCFBF6EA);
        }
    }

    /** 爆料/舆情/热点：一只手举着写满字的纸。 */
    private static void drawPaper(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int paperX = x + w / 4;
        int paperW = w / 2;
        int paperTop = y + 3;
        int paperBottom = y + h - 5;
        graphics.fill(paperX, paperTop, paperX + paperW, paperBottom, 0xFFF7F1E3);
        graphics.fill(paperX, paperTop, paperX + paperW, paperTop + 2, 0xFFB03024);
        for (int line = paperTop + 5; line + 1 < paperBottom - 2; line += 4) {
            int len = paperW - 4 - ((line / 4) % 3) * 2;
            graphics.fill(paperX + 2, line, paperX + Math.max(paperX + 4, paperX + len), line + 1, 0xAA2A2620);
        }
        // 手
        graphics.fill(paperX + paperW - 3, paperBottom - 5, paperX + paperW + 4, paperBottom, dark);
        // 角落的印章
        graphics.fill(paperX + paperW - 7, paperTop + 3, paperX + paperW - 2, paperTop + 7, 0xCCB03024);
    }

    /** 股权激励/评级上调：一只金杯。 */
    private static void drawTrophy(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int gold = mix(0xFFE0B040, accent, 0.25F);
        int cx = x + w / 2;
        int cupW = Math.min(w - 12, Math.max(12, w / 2));
        int cupTop = y + 4;
        int cupBottom = y + h / 2;
        // 杯身（上宽下窄）
        graphics.fill(cx - cupW / 2, cupTop, cx + cupW / 2, cupBottom - 4, gold);
        graphics.fill(cx - cupW / 2 + 2, cupBottom - 4, cx + cupW / 2 - 2, cupBottom, mix(gold, dark, 0.35F));
        // 把手
        graphics.fill(cx - cupW / 2 - 4, cupTop + 2, cx - cupW / 2, cupTop + 5, gold);
        graphics.fill(cx - cupW / 2 - 4, cupTop + 2, cx - cupW / 2 - 2, cupTop + 9, gold);
        graphics.fill(cx + cupW / 2, cupTop + 2, cx + cupW / 2 + 4, cupTop + 5, gold);
        graphics.fill(cx + cupW / 2 + 2, cupTop + 2, cx + cupW / 2 + 4, cupTop + 9, gold);
        // 杯口与高光
        graphics.fill(cx - cupW / 2, cupTop - 2, cx + cupW / 2, cupTop, mix(gold, 0xFFFFFFFF, 0.35F));
        graphics.fill(cx - cupW / 4, cupTop + 2, cx - cupW / 4 + 2, cupBottom - 6, 0x88FFF8D8);
        // 杯脚和底座
        int stemTop = cupBottom;
        graphics.fill(cx - 2, stemTop, cx + 2, stemTop + 5, gold);
        int baseW = Math.max(12, cupW / 2);
        graphics.fill(cx - baseW / 2, stemTop + 5, cx + baseW / 2, stemTop + 8, dark);
        graphics.fill(cx - baseW / 2 - 2, stemTop + 8, cx + baseW / 2 + 2, stemTop + 10, gold);
        // 杯身一颗星
        graphics.fill(cx - 1, cupTop + 5, cx + 1, cupTop + 9, 0xFFFFF2B0);
        graphics.fill(cx - 3, cupTop + 7, cx + 3, cupTop + 8, 0xFFFFF2B0);
    }

    /** 低息融资/走红/风口：一盏发光的灯泡。 */
    private static void drawLight(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int glow = mix(0xFFFFE37A, accent, 0.20F);
        int cx = x + w / 2;
        int cy = y + h / 2;
        int r = Math.max(6, Math.min(w, h) / 4);
        // 光晕
        for (int i = 3; i >= 1; i--) {
            graphics.fill(cx - r - i * 2, cy - r - i, cx + r + i * 2, cy + r + i, 0x22FFE37A);
        }
        // 灯泡
        graphics.fill(cx - r, cy - r + 2, cx + r, cy + r - 2, glow);
        graphics.fill(cx - r + 2, cy - r, cx + r - 2, cy + r, glow);
        graphics.fill(cx - r + 2, cy - r + 2, cx - r + 4, cy - r + 6, 0xCCFFFBE0);
        // 灯丝
        graphics.fill(cx - 2, cy - r + 3, cx + 2, cy - r + 4, dark);
        graphics.fill(cx - 3, cy - r + 3, cx - 2, cy + 1, dark);
        graphics.fill(cx + 2, cy - r + 3, cx + 3, cy + 1, dark);
        graphics.fill(cx - 3, cy + 1, cx + 3, cy + 2, dark);
        // 灯座
        int baseTop = cy + r;
        graphics.fill(cx - r / 2 - 1, baseTop, cx + r / 2 + 2, baseTop + 2, dark);
        graphics.fill(cx - r / 2, baseTop + 2, cx + r / 2 + 1, baseTop + 4, mix(dark, 0xFFFFFFFF, 0.25F));
        graphics.fill(cx - r / 2 + 1, baseTop + 4, cx + r / 2, baseTop + 6, dark);
        // 光芒
        graphics.fill(cx - 1, y + 1, cx + 1, y + 3, 0xCCFFE37A);
        graphics.fill(x + 2, cy - 1, x + 4, cy + 1, 0xCCFFE37A);
        graphics.fill(x + w - 4, cy - 1, x + w - 2, cy + 1, 0xCCFFE37A);
    }

    /** 政策名单/绿色能源：一面飘着的旗。 */
    private static void drawFlag(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int flagColor = mix(0xFFB03024, accent, 0.30F);
        int poleX = x + w / 5;
        int poleTop = y + 4;
        int poleBottom = y + h - 2;
        graphics.fill(poleX, poleTop, poleX + 2, poleBottom, dark);
        graphics.fill(poleX - 2, poleBottom - 2, poleX + 4, poleBottom, mix(dark, 0xFF000000, 0.25F));
        // 旗面（两段起伏）
        int flagTop = poleTop + 2;
        int flagH = Math.max(8, h / 2);
        int flagW = Math.max(14, w - (poleX - x) - 6);
        graphics.fill(poleX + 2, flagTop, poleX + 2 + flagW - 4, flagTop + flagH, flagColor);
        graphics.fill(poleX + 2 + flagW - 4, flagTop + 2, poleX + 2 + flagW, flagTop + flagH - 2, flagColor);
        graphics.fill(poleX + 2 + flagW - 2, flagTop + 1, poleX + 2 + flagW, flagTop + flagH / 2, mix(flagColor, 0xFFFFFFFF, 0.25F));
        // 旗上的条带和小星
        graphics.fill(poleX + 4, flagTop + 3, poleX + 2 + flagW - 6, flagTop + 4, 0xCCFFF8E0);
        graphics.fill(poleX + 4, flagTop + flagH - 5, poleX + 2 + flagW - 6, flagTop + flagH - 4, 0xCCFFF8E0);
        int starX = poleX + 8;
        int starY = flagTop + flagH / 2 - 2;
        graphics.fill(starX, starY - 1, starX + 1, starY + 3, 0xFFFFF2B0);
        graphics.fill(starX - 2, starY, starX + 3, starY + 1, 0xFFFFF2B0);
        graphics.fill(starX - 1, starY + 1, starX + 2, starY + 2, 0xFFFFF2B0);
    }

    /** 海外大单/出口：一艘装满集装箱的货轮。 */
    private static void drawShip(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int hull = mix(accent, 0xFF2B3A4A, 0.40F);
        int waterY = y + h - Math.max(5, h / 4);
        // 海面
        graphics.fill(x, waterY, x + w, y + h, mix(accent, 0xFF3B6E9E, 0.55F));
        for (int wave = x + 2; wave + 6 < x + w; wave += 10) {
            graphics.fill(wave, waterY + 2, wave + 5, waterY + 3, 0x66E8F4FF);
            graphics.fill(wave + 4, waterY + 6, wave + 9, waterY + 7, 0x44E8F4FF);
        }
        // 船身（梯形）
        int hullTop = waterY - Math.max(5, h / 5);
        int left = x + w / 8;
        int right = x + w - w / 10;
        graphics.fill(left, hullTop, right, hullTop + 3, hull);
        graphics.fill(left + 3, hullTop + 3, right - 3, waterY + 2, hull);
        graphics.fill(left + 8, waterY + 2, right - 8, waterY + 4, mix(hull, 0xFF000000, 0.30F));
        // 集装箱
        int boxW = Math.max(5, w / 8);
        int boxH = Math.max(4, h / 6);
        int rowY = hullTop - boxH;
        int[] colors = {0xFFB5562E, 0xFF3E7CB1, 0xFF9A7217, 0xFF2E7D53};
        int count = Math.max(3, Math.min(5, (right - left) / (boxW + 1)));
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < count - row; i++) {
                int bx = left + 3 + i * (boxW + 1);
                int by = rowY - row * boxH;
                int color = colors[(i + row) % colors.length];
                graphics.fill(bx, by, bx + boxW, by + boxH - 1, color);
                graphics.fill(bx, by, bx + boxW, by + 1, mix(color, 0xFFFFFFFF, 0.25F));
            }
        }
        // 船头/烟囱
        int cabinX = right - boxW - 2;
        graphics.fill(cabinX, hullTop - boxH * 2 - 3, cabinX + boxW, hullTop - boxH * 2 + 2, 0xFFF2EFE6);
        graphics.fill(cabinX + 1, hullTop - boxH * 2 - 5, cabinX + 3, hullTop - boxH * 2 - 3, 0xFF4B4B4B);
        // 船尾小旗
        graphics.fill(x + w / 12, hullTop - 4, x + w / 12 + 1, hullTop + 1, dark);
        graphics.fill(x + w / 12 + 1, hullTop - 4, x + w / 12 + 5, hullTop - 2, 0xFFB03024);
    }

    /** 政府扶持/托底保护：一面盾牌。 */
    private static void drawShield(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int body = mix(0xFF3E7CB1, accent, 0.35F);
        int cx = x + w / 2;
        int top = y + 4;
        int bottom = y + h - 3;
        int half = Math.min(w / 3, h / 3);
        // 盾牌上半（直边），下半收尖
        graphics.fill(cx - half, top, cx + half, bottom - half / 2, body);
        graphics.fill(cx - half + 2, bottom - half / 2, cx + half - 2, bottom - half / 4, body);
        graphics.fill(cx - half + 4, bottom - half / 4, cx + half - 4, bottom, body);
        graphics.fill(cx - half + 6, bottom - 2, cx + half - 6, bottom, dark);
        // 描边
        graphics.fill(cx - half, top, cx + half, top + 2, mix(body, 0xFFFFFFFF, 0.35F));
        graphics.fill(cx - half, top, cx - half + 2, bottom - half / 2, mix(body, 0xFFFFFFFF, 0.25F));
        graphics.fill(cx + half - 2, top, cx + half, bottom - half / 2, dark);
        // 中间的对勾标志
        graphics.fill(cx - 3, top + half, cx - 1, top + half + 5, 0xFFFBF6EA);
        graphics.fill(cx - 1, top + half + 3, cx + 2, top + half + 5, 0xFFFBF6EA);
        graphics.fill(cx + 2, top + half - 1, cx + 4, top + half + 4, 0xFFFBF6EA);
    }

    /** 打脸：一条上扬的行情线 + 被划掉的「泡沫」气泡。 */
    private static void drawSlap(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int up = NewsColors.up();
        int dark = mix(accent, 0xFF000000, 0.5F);
        // 上扬折线
        int points = Math.max(4, Math.min(8, w / 5));
        int stepX = Math.max(2, (w - 6) / points);
        int prevX = x + 3;
        int prevY = y + h - 4;
        for (int i = 1; i <= points; i++) {
            int px = x + 3 + i * stepX;
            int py = y + h - 4 - (h - 10) * i / points;
            int dx = px - prevX;
            int dy = py - prevY;
            int steps = Math.max(Math.abs(dx), Math.abs(dy));
            for (int t = 0; t <= steps; t++) {
                int rx = dx == 0 ? prevX : prevX + dx * t / Math.abs(dx);
                int ry = dy == 0 ? prevY : prevY + dy * t / Math.abs(dy);
                graphics.fill(rx, ry, rx + 2, ry + 2, up);
            }
            prevX = px;
            prevY = py;
        }
        // 气泡（专家说的「泡沫」）
        int bx = x + 3;
        int by = y + 3;
        int bw = Math.min(w - 6, Math.max(16, w / 2));
        int bh = Math.min(h - 12, Math.max(10, h / 3));
        graphics.fill(bx, by, bx + bw, by + bh, 0xFFF7F1E3);
        graphics.renderOutline(bx, by, bw, bh, 0xFF2A2620);
        graphics.fill(bx + 3, by + bh, bx + 6, by + bh + 3, 0xFFF7F1E3);
        // 气泡里的叉
        int cx = bx + bw / 2;
        int cy = by + bh / 2;
        for (int i = -4; i <= 4; i++) {
            graphics.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, 0xFFB03024);
            graphics.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, 0xFFB03024);
        }
        // 右侧一个小红脸
        int faceR = Math.max(4, Math.min(w, h) / 10);
        int fx = x + w - faceR - 3;
        int fy = y + faceR + 3;
        for (int dy = -faceR; dy <= faceR; dy++) {
            int half = (int) Math.sqrt(Math.max(0, faceR * faceR - dy * dy));
            graphics.fill(fx - half, fy + dy, fx + half, fy + dy + 1, 0xFFE07A5F);
        }
        graphics.fill(fx - faceR / 2, fy - faceR / 3, fx - faceR / 2 + 1, fy - faceR / 3 + 2, 0xFF2A2620);
        graphics.fill(fx + faceR / 2 - 1, fy - faceR / 3, fx + faceR / 2, fy - faceR / 3 + 2, 0xFF2A2620);
        graphics.fill(fx - faceR / 3, fy + faceR / 3, fx + faceR / 3, fy + faceR / 3 + 1, dark);
    }

    /** 王冠：全资控股 / 超级成就。 */
    private static void drawCrown(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int gold = mix(0xFFE0B040, accent, 0.22F);
        int dark = mix(accent, 0xFF000000, 0.55F);
        int cx = x + w / 2;
        int baseY = y + h - 5;
        int crownW = Math.min(w - 8, Math.max(18, w * 2 / 3));
        int crownH = Math.min(h - 10, Math.max(10, h / 2));
        int left = cx - crownW / 2;
        for (int dx = 0; dx < crownW; dx++) {
            double nx = (double) dx / Math.max(1, crownW - 1);
            double peak = Math.max(0.0D, 1.0D - Math.abs(nx - 0.5D) * 4.0D);
            double side = Math.max(0.0D, 1.0D - Math.min(nx, 1.0D - nx) * 6.0D);
            double height = Math.max(peak, side * 0.7D);
            int top = baseY - (int) (crownH * (0.45D + 0.55D * height));
            graphics.fill(left + dx, top, left + dx + 1, baseY, gold);
        }
        graphics.fill(left - 2, baseY - 3, left + crownW + 2, baseY, dark);
        graphics.fill(left, baseY - 4, left + crownW, baseY - 3, mix(gold, 0xFFFFFFFF, 0.35F));
        int gem = Math.max(2, crownW / 8);
        graphics.fill(cx - gem, baseY - crownH / 3, cx + gem, baseY - crownH / 3 + gem, 0xFFB03024);
        graphics.fill(left + crownW / 4, baseY - crownH / 4, left + crownW / 4 + gem,
                baseY - crownH / 4 + gem, 0xFF3F7FD0);
        graphics.fill(left + crownW * 3 / 4 - gem, baseY - crownH / 4, left + crownW * 3 / 4,
                baseY - crownH / 4 + gem, 0xFF3FA06A);
    }

    /** 银行/钱袋：柱廊建筑 + 一个鼓鼓的钱袋。 */
    private static void drawBank(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int stone = mix(0xFFD9CDB0, accent, 0.18F);
        int baseY = y + h - 2;
        int top = y + h / 3;
        int roofH = Math.max(3, h / 6);
        // 屋顶三角
        int mid = x + w / 2;
        for (int dy = 0; dy < roofH; dy++) {
            int half = (int) ((double) (w / 2 - 3) * dy / Math.max(1, roofH));
            graphics.fill(mid - half, top - roofH + dy, mid + half, top - roofH + dy + 1, stone);
        }
        // 柱廊
        int cols = 4;
        for (int i = 0; i < cols; i++) {
            int cx = x + 4 + (w - 8) * i / Math.max(1, cols - 1);
            graphics.fill(cx - 1, top, cx + 1, baseY - 3, stone);
        }
        graphics.fill(x + 2, top, x + w - 2, top + 2, dark);
        graphics.fill(x + 2, baseY - 4, x + w - 2, baseY - 1, dark);
        // 钱袋
        int bagR = Math.max(4, Math.min(w, h) / 8);
        int bx = x + w - bagR - 4;
        int by = baseY - bagR * 2 - 2;
        for (int dy = -bagR; dy <= bagR; dy++) {
            int half = (int) Math.sqrt(Math.max(0, bagR * bagR - dy * dy));
            graphics.fill(bx - half, by + dy, bx + half, by + dy + 1, 0xFFC9A227);
        }
        graphics.fill(bx - 2, by - bagR - 3, bx + 2, by - bagR, 0xFF8B6E1B);
        graphics.fill(bx - 1, by - 1, bx + 2, by + 2, 0xFF6B5312);
    }

    /** 抛售：一根大阴线 + 往下掉的 K 线/钞票。 */
    private static void drawDump(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int down = NewsColors.down();
        int dark = mix(accent, 0xFF000000, 0.55F);
        int cx = x + w / 2;
        int bodyW = Math.max(5, w / 5);
        int bodyTop = y + h / 4;
        int bodyBottom = y + h - 5;
        graphics.fill(cx - bodyW / 2, bodyTop, cx + bodyW / 2, bodyBottom, down);
        graphics.fill(cx - 1, y + 3, cx + 1, bodyTop, dark);
        graphics.fill(cx - 1, bodyBottom, cx + 1, y + h - 1, dark);
        // 两侧飞出的钞票
        for (int i = 0; i < 4; i++) {
            int side = i % 2 == 0 ? -1 : 1;
            int bx = cx + side * (bodyW + 5 + (i / 2) * 8);
            int by = y + 5 + i * (h / 6);
            if (bx < x + 1 || bx + 7 > x + w - 1) {
                continue;
            }
            graphics.fill(bx, by, bx + 7, by + 4, mix(dark, 0xFF6FBF7A, 0.55F));
            graphics.fill(bx + 2, by + 1, bx + 4, by + 3, 0xCCFFFFFF);
        }
        // 向下箭头
        for (int i = 0; i < 5; i++) {
            graphics.fill(x + 3 + i, y + 4 + i, x + w - 3 - i, y + 6 + i, down);
        }
    }

    /** 庆功/颁奖：彩带 + 气球。 */
    private static void drawParty(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int[] colors = {0xFFB03024, 0xFFE0B040, 0xFF3F7FD0, 0xFF3FA06A, 0xFF7A5296};
        for (int i = 0; i < 3; i++) {
            int r = Math.max(4, Math.min(w, h) / 9);
            int bx = x + w / 4 + i * (w / 4);
            int by = y + h / 3 + (i % 2) * (h / 8);
            int color = colors[i % colors.length];
            for (int dy = -r; dy <= r; dy++) {
                int half = (int) Math.sqrt(Math.max(0, r * r - dy * dy));
                graphics.fill(bx - half, by + dy, bx + half, by + dy + 1, color);
            }
            graphics.fill(bx, by + r, bx + 1, by + r + 5, 0xAA2A2620);
        }
        for (int i = 0; i < 10; i++) {
            int sx = x + 3 + (i * 7) % Math.max(4, w - 6);
            int sy = y + 2 + (i * 5) % Math.max(4, h - 8);
            graphics.fill(sx, sy, sx + 2, sy + 2, colors[i % colors.length]);
        }
        int bandY = y + h - 5;
        graphics.fill(x + 2, bandY, x + w - 2, bandY + 3, mix(0xFFB03024, accent, 0.25F));
        graphics.fill(x + 4, bandY + 1, x + w - 4, bandY + 2, 0x88FFF2D0);
    }

    /** 店铺/门店：遮阳棚 + 橱窗。 */
    private static void drawShop(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int baseY = y + h - 2;
        int top = y + h / 3;
        graphics.fill(x + 4, top, x + w - 4, baseY, mix(0xFFF1E7D2, accent, 0.18F));
        int stripes = Math.max(4, (w - 8) / 5);
        int sw = Math.max(1, (w - 8) / stripes);
        for (int i = 0; i < stripes; i++) {
            int left = x + 4 + i * sw;
            graphics.fill(left, top - 5, left + sw, top, i % 2 == 0 ? 0xFFB03024 : 0xFFF7F1E3);
        }
        int winW = Math.max(4, (w - 16) / 2);
        graphics.fill(x + 7, top + 4, x + 7 + winW, baseY - 3, 0xFF9CC4E0);
        graphics.fill(x + w - 7 - winW, top + 4, x + w - 7, baseY - 3, 0xFF9CC4E0);
        graphics.fill(x + w / 2 - 2, top + 6, x + w / 2 + 3, baseY, dark);
        graphics.fill(x + w / 2 + 1, top + 6 + (baseY - top) / 2, x + w / 2 + 2,
                top + 6 + (baseY - top) / 2 + 1, 0xFFE0B040);
        graphics.fill(x + 4, top, x + w - 4, top + 1, 0x55000000);
    }

    /** 汽车：一辆侧面的车 + 路面（新车、订单、交通新闻）。 */
    private static void drawCar(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int baseY = y + h - 4;
        graphics.fill(x, baseY, x + w, y + h, mix(dark, 0xFF000000, 0.35F));
        int bodyTop = y + h / 2 - 1;
        int bodyLeft = x + w / 8;
        int bodyRight = x + w - w / 8;
        graphics.fill(bodyLeft, bodyTop, bodyRight, baseY, accent);
        int roofLeft = x + w / 4;
        int roofRight = x + w - w / 4;
        int roofTop = bodyTop - Math.max(4, h / 3);
        graphics.fill(roofLeft, roofTop, roofRight, bodyTop, mix(accent, 0xFF000000, 0.3F));
        int winW = Math.max(3, (roofRight - roofLeft - 8) / 2);
        graphics.fill(roofLeft + 3, roofTop + 2, roofLeft + 3 + winW, bodyTop - 1, 0xFF9CC4E0);
        graphics.fill(roofRight - 3 - winW, roofTop + 2, roofRight - 3, bodyTop - 1, 0xFF9CC4E0);
        int wheel = Math.max(4, h / 6);
        int wheelY = baseY - wheel;
        int wheelLeft = bodyLeft + w / 10;
        int wheelRight = bodyRight - w / 10 - wheel;
        fillRound(graphics, wheelLeft, wheelY, wheel, wheel, mix(dark, 0xFF000000, 0.55F));
        fillRound(graphics, wheelRight, wheelY, wheel, wheel, mix(dark, 0xFF000000, 0.55F));
        if (wheel > 4) {
            graphics.fill(wheelLeft + 2, wheelY + 2, wheelLeft + wheel - 2, wheelY + wheel - 2,
                    mix(accent, 0xFFFFFFFF, 0.55F));
            graphics.fill(wheelRight + 2, wheelY + 2, wheelRight + wheel - 2, wheelY + wheel - 2,
                    mix(accent, 0xFFFFFFFF, 0.55F));
        }
        graphics.fill(bodyRight - 3, bodyTop + 2, bodyRight, bodyTop + 4, 0xFFFFE38A);
    }

    /** 飞机：机身 + 后掠的翅膀 + 尾翼（航线、航空新闻）。 */
    private static void drawPlane(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.6F);
        int midY = y + h * 3 / 10;
        graphics.fill(x + 2, y + h - 8, x + w / 3, y + h - 5, 0x55FFFFFF);
        graphics.fill(x + w / 2, y + h - 4, x + w - 3, y + h - 1, 0x44FFFFFF);
        int left = x + w / 5;
        int right = x + w - w / 10;
        graphics.fill(left, midY - 2, right, midY + 2, dark);
        graphics.fill(right, midY - 1, right + Math.max(2, w / 12), midY + 1,
                mix(dark, 0xFF000000, 0.3F));
        graphics.fill(right - 8, midY - 3, right - 4, midY - 2, 0xFFF7F2E4);
        int wingLeft = x + w / 3;
        int wingW = Math.max(8, w / 3);
        int wingRows = Math.max(4, h / 4);
        for (int i = 0; i < wingRows; i++) {
            int wingL = wingLeft - i;
            int wingR = wingLeft + wingW - i * 2;
            if (wingR > wingL) {
                graphics.fill(wingL, midY + 2 + i, wingR, midY + 3 + i, mix(dark, 0xFF000000, 0.25F));
            }
        }
        // 尾翼往上长，但不能高过画面顶边（画出去会盖到相框上）
        int finH = Math.max(2, Math.min(Math.max(4, h / 3), midY - 2 - y));
        for (int i = 0; i < finH; i++) {
            graphics.fill(left - 1, midY - 2 - i, left + 3 + Math.max(1, w / 16), midY - 1 - i, dark);
        }
        graphics.fill(left - 1, midY + 1, left + Math.max(4, w / 10), midY + 3, dark);
        for (int i = 0; i < 4; i++) {
            int winX = left + 4 + i * Math.max(4, w / 8);
            if (winX < right - 8) {
                graphics.fill(winX, midY - 1, winX + 2, midY, 0xFFF7F2E4);
            }
        }
    }

    /** 房子：屋顶 + 墙 + 门 + 窗（新盘、地产新闻）。 */
    private static void drawHouse(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int baseY = y + h - 3;
        int wallTop = y + h / 2 + 1;
        int wallLeft = x + w / 5;
        int wallRight = x + w - w / 5;
        graphics.fill(wallLeft, wallTop, wallRight, baseY, mix(0xFFF1E7D2, accent, 0.16F));
        int peakX = x + w / 2;
        int roofH = Math.max(5, h / 3);
        int half = Math.max(4, (wallRight - wallLeft) / 2 + 3);
        for (int row = 0; row < roofH; row++) {
            int grow = Math.max(2, half * row / roofH);
            int roofY = wallTop - roofH + row;
            graphics.fill(peakX - grow, roofY, peakX + grow, roofY + 1, dark);
        }
        int doorW = Math.max(3, (wallRight - wallLeft) / 5);
        int doorH = Math.max(4, (baseY - wallTop) - 3);
        graphics.fill(peakX - doorW / 2, baseY - doorH, peakX + doorW / 2, baseY, dark);
        int winW = Math.max(2, doorW / 2 + 1);
        int winY = wallTop + 3;
        graphics.fill(wallLeft + 3, winY, wallLeft + 3 + winW, winY + winW, 0xFF9CC4E0);
        graphics.fill(wallRight - 3 - winW, winY, wallRight - 3, winY + winW, 0xFF9CC4E0);
    }

    /** 一碗热汤：瓷碗 + 汤 + 筷子（餐饮、食堂新闻）。 */
    private static void drawBowl(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int bowlTop = y + h / 2 + 1;
        int baseY = y + h - 5;
        int cx = x + w / 2;
        int rimHalf = Math.max(8, w / 3);
        graphics.fill(x, baseY + 2, x + w, y + h, mix(dark, 0xFF000000, 0.25F));
        int rows = Math.max(4, baseY - bowlTop);
        for (int i = 0; i < rows; i++) {
            int half = Math.max(3, rimHalf * (rows - i) / rows);
            float shade = i < rows - 3 ? 0.0F : 0.22F;
            graphics.fill(cx - half, bowlTop + i, cx + half, bowlTop + i + 1,
                    mix(0xFFEDE3CC, 0xFF000000, shade));
        }
        int rimLeft = Math.max(x, cx - rimHalf - 1);
        int rimRight = Math.min(x + w, cx + rimHalf + 1);
        graphics.fill(rimLeft, bowlTop - 1, rimRight, bowlTop, dark);
        graphics.fill(rimLeft + 2, bowlTop + 1, rimRight - 2, bowlTop + 3, 0xFFC98A3B);
        graphics.fill(cx - rimHalf / 3, baseY, cx + rimHalf / 3, baseY + 2, dark);
        // 筷子：右下角伸出来的两根（越界就夹回画面里）
        int stickLeft = Math.min(x + w - 4, cx + rimHalf - 8);
        int stickRight = Math.min(x + w, cx + rimHalf + 5);
        graphics.fill(stickLeft, Math.max(y, bowlTop - 10), stickRight, Math.max(y + 1, bowlTop - 9),
                0xFF8A5A2E);
        graphics.fill(Math.min(x + w - 4, cx + rimHalf - 10), Math.max(y, bowlTop - 6),
                Math.min(x + w, cx + rimHalf + 3), Math.max(y + 1, bowlTop - 5), 0xFFB5713A);
        graphics.fill(cx - 9, Math.max(y, bowlTop - 9), cx - 8, bowlTop - 4, 0x99FFFFFF);
        graphics.fill(cx - 1, Math.max(y, bowlTop - 12), cx, Math.max(y + 1, bowlTop - 5),
                0x99FFFFFF);
    }

    /** 麦穗：几株麦子（粮食、原料、农业新闻）。 */
    private static void drawWheat(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.32F);
        int grain = mix(0xFFD9A93B, accent, 0.28F);
        int baseY = y + h - 2;
        int stems = Math.max(3, w / 12);
        for (int i = 0; i < stems; i++) {
            int sx = x + 4 + i * ((w - 9) / Math.max(1, stems - 1));
            int topY = y + h / 3 + (i % 2) * 2;
            graphics.fill(sx, topY, sx + 1, baseY, dark);
            for (int k = 0; k < 5; k++) {
                int gy = topY + k * 2;
                int shift = k % 2;
                graphics.fill(sx - 2 + shift, gy, sx + 2 + shift, gy + 1, grain);
            }
        }
        graphics.fill(x, baseY, x + w, baseY + 1, dark);
    }

    /** 书本：摊开的书 + 行线（课程、教材、出版新闻）。 */
    private static void drawBook(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int left = x + w / 6;
        int right = x + w - w / 6;
        int mid = x + w / 2;
        int top = y + h / 5;
        int bottom = y + h - Math.max(3, h / 5);
        graphics.fill(left, top, right, bottom, 0xFFF3EAD8);
        graphics.fill(mid - 1, top, mid + 1, bottom, dark);
        for (int i = 0; i < 3; i++) {
            int ly = top + 4 + i * 4;
            if (ly < bottom - 2) {
                graphics.fill(left + 3, ly, mid - 3, ly + 1, 0xFFB9AC91);
                graphics.fill(mid + 3, ly, right - 3, ly + 1, 0xFFB9AC91);
            }
        }
        graphics.fill(left - 1, bottom - 1, right + 1, bottom + 1, dark);
    }

    /** 胶囊药丸：一大一小两颗（新药、医疗新闻）。 */
    private static void drawPill(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int cx = x + w / 2;
        int cy = y + h / 2 - 2;
        int cw = Math.max(12, w / 2);
        int ch = Math.max(6, h / 3);
        int left = cx - cw / 2;
        int top = cy - ch / 2;
        fillRound(graphics, left, top, cw, ch, 0xFFF3EAD8);
        graphics.fill(left, top + 1, cx, top + ch - 1, 0xFFB03024);
        graphics.fill(left + 1, top, cx, top + 2, 0xFFB03024);
        graphics.fill(left + 1, top + ch - 2, cx, top + ch, 0xFFB03024);
        graphics.fill(left + 2, top + 2, left + 4, top + ch - 2, 0x44FFFFFF);
        int pw = Math.max(5, cw / 3);
        int ph = Math.max(4, ch / 2);
        int py = y + h - ph - 3;
        fillRound(graphics, x + 4, py, pw, ph, 0xFFD9C89B);
        fillRound(graphics, x + 5 + pw, py, pw, ph, dark);
    }

    /** 胶片：一段带齿孔的电影胶片（影视、节目、票房新闻）。 */
    private static void drawFilm(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.62F);
        int top = y + Math.max(3, h / 4);
        int bottom = y + h - Math.max(3, h / 4);
        int left = x + 2;
        int right = x + w - 2;
        graphics.fill(left, top, right, bottom, dark);
        for (int holeX = left + 2; holeX < right - 3; holeX += 5) {
            graphics.fill(holeX, top + 1, holeX + 2, top + 3, 0xFFF3EAD8);
            graphics.fill(holeX, bottom - 3, holeX + 2, bottom - 1, 0xFFF3EAD8);
        }
        int frames = Math.max(2, (right - left - 4) / 14);
        int fw = Math.max(6, (right - left - 4) / frames);
        for (int i = 0; i < frames; i++) {
            int fx = left + 2 + i * fw;
            if (fx + fw - 3 <= right - 1) {
                graphics.fill(fx, top + 4, fx + fw - 3, bottom - 4, mix(accent, 0xFFFFFFFF, 0.58F));
            }
        }
    }

    /** 火焰：从柴堆上升起来的火（火灾、事故、停产新闻）。 */
    private static void drawFire(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int baseY = y + h - 2;
        int cx = x + w / 2;
        int maxH = Math.max(6, baseY - y - 1);
        int maxHalf = Math.max(3, w / 4);
        for (int i = 0; i < maxH; i++) {
            int frac = i * 100 / maxH;
            // 火苗下宽上尖：宽度按开方收，像素画出来才像一团火而不是一个三角
            int half = Math.max(1, (int) (maxHalf * Math.sqrt(frac / 100.0D)));
            int fy = baseY - maxH + i;
            graphics.fill(cx - half, fy, cx + half, fy + 1, 0xFFD2542A);
            if (frac > 35) {
                int inner = Math.max(1, half * 62 / 100);
                graphics.fill(cx - inner, fy, cx + inner, fy + 1, 0xFFE8A33B);
            }
            if (frac > 68) {
                int core = half * 32 / 100;
                if (core > 0) {
                    graphics.fill(cx - core, fy, cx + core, fy + 1, 0xFFF6DC7A);
                }
            }
        }
        graphics.fill(cx - Math.max(4, w / 5), baseY, cx + Math.max(4, w / 5), baseY + 2, dark);
        graphics.fill(cx - Math.max(6, w / 4), baseY - 1, cx - Math.max(3, w / 5), baseY + 1, dark);
    }

    /** 钥匙：一把金色钥匙（授信、贷款、掌控类新闻）。 */
    private static void drawKey(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int gold = 0xFFC9962E;
        int cy = y + h / 2;
        int ring = Math.max(8, h / 2);
        int rx = x + Math.max(6, w / 4);
        fillRound(graphics, rx - ring / 2, cy - ring / 2, ring, ring, gold);
        if (ring > 6) {
            graphics.fill(rx - ring / 2 + 3, cy - ring / 2 + 3, rx + ring / 2 - 3, cy + ring / 2 - 3,
                    mix(accent, 0xFFFFFFFF, 0.8F));
        }
        int stemLeft = rx + ring / 2 - 1;
        int stemRight = x + w - Math.max(4, w / 10);
        graphics.fill(stemLeft, cy - 2, stemRight, cy + 2, gold);
        graphics.fill(stemLeft, cy - 2, stemRight, cy - 1, 0x44FFFFFF);
        graphics.fill(stemRight - 8, cy + 2, stemRight - 6, cy + 6, gold);
        graphics.fill(stemRight - 3, cy + 2, stemRight, cy + 5, gold);
    }

    /** 服务器机柜：一排排机箱 + 指示灯（数据中心、芯片、算力新闻）。 */
    private static void drawServer(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.6F);
        int left = x + Math.max(3, w / 5);
        int right = x + w - Math.max(3, w / 5);
        graphics.fill(left - 1, y + 1, right + 1, y + h - 1, mix(0xFF2A2620, accent, 0.2F));
        int rows = Math.max(3, (h - 4) / 6);
        int rowH = Math.max(3, (h - 6) / rows);
        for (int i = 0; i < rows; i++) {
            int ry = y + 3 + i * rowH;
            if (ry + 3 > y + h - 1) {
                break;
            }
            graphics.fill(left + 2, ry, right - 2, ry + Math.min(3, rowH - 1), dark);
            graphics.fill(right - 5, ry + 1, right - 3, ry + 2, i % 2 == 0 ? 0xFF6FE08A : 0xFFE0B040);
            graphics.fill(left + 3, ry + 1, right - 8, ry + 2, 0x882F5FA8);
        }
    }

    /** 天平：立柱 + 横梁 + 两只托盘（监管、审判、对账新闻）。 */
    private static void drawScales(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int metal = 0xFFB08A3A;
        int dark = mix(accent, 0xFF000000, 0.45F);
        int cx = x + w / 2;
        int baseY = y + h - 2;
        int topY = y + 3;
        graphics.fill(cx - 1, topY, cx + 2, baseY - 1, metal);
        graphics.fill(cx - Math.max(5, w / 5), baseY - 2, cx + Math.max(5, w / 5), baseY, dark);
        int arm = Math.max(6, w / 3);
        graphics.fill(cx - arm, topY, cx + arm, topY + 2, metal);
        int panW = Math.max(4, arm / 2);
        int panY = topY + Math.max(6, h / 3);
        graphics.fill(cx - arm, topY + 2, cx - arm + 1, panY, metal);
        graphics.fill(cx + arm - 1, topY + 2, cx + arm, panY, metal);
        graphics.fill(cx - arm - panW / 2, panY, cx - arm + panW / 2, panY + 2, metal);
        graphics.fill(cx + arm - panW / 2, panY, cx + arm + panW / 2, panY + 2, metal);
    }

    /** 做空狙击/查账：一张写满条目的报告，前面照着一只放大镜。 */
    private static void drawSearch(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int cx = x + w / 2;
        int paperW = Math.max(16, Math.min(40, w / 4));
        int left = cx - paperW * 3 / 4;
        int top = y + 2;
        int bottom = y + h - 2;
        graphics.fill(left, top, left + paperW, bottom, 0xFFF7F1E3);
        graphics.fill(left, top, left + paperW, top + 2, 0xFFB03024);
        for (int line = top + 5; line + 1 < bottom - 2; line += 4) {
            int len = paperW - 8 - ((line / 4) % 3) * 3;
            int right = Math.min(left + paperW - 2, left + 2 + Math.max(6, len));
            if (right > left + 3) {
                graphics.fill(left + 2, line, right, line + 1, 0xAA2A2620);
            }
        }
        // 放大镜：镜框 + 镜片 + 斜着伸出去的手柄
        int lens = Math.max(5, Math.min(h / 2, w / 5));
        int lx = cx + paperW / 2;
        int ly = y + h / 2;
        fillRound(graphics, lx - lens, ly - lens, lens * 2, lens * 2, dark);
        fillRound(graphics, lx - lens + 2, ly - lens + 2, lens * 2 - 4, lens * 2 - 4, 0xFFE9F1F6);
        graphics.fill(lx - lens / 2, ly - lens + 3, lx - lens / 2 + 2, ly - lens / 2, 0x88FFFFFF);
        for (int i = 0; i < lens; i++) {
            int px = lx + lens - 2 + i;
            int py = ly + lens - 2 + i;
            if (px + 2 <= x + w && py + 2 <= y + h) {
                graphics.fill(px, py, px + 2, py + 2, dark);
            }
        }
    }

    /** 价格战/降价/大促：一张拴着绳子的价签，签上印着向下的红箭头。 */
    private static void drawTag(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int cx = x + w / 2;
        int cy = y + h / 2;
        int tagW = Math.max(18, Math.min(46, w / 3));
        int tagH = Math.max(10, Math.min(22, h / 2 + 2));
        int left = cx - tagW / 2;
        int top = cy - tagH / 2;
        graphics.fill(left, top, left + tagW, top + tagH, 0xFFF3EAD8);
        graphics.fill(left + 2, top + 2, left + tagW - 2, top + tagH - 2, 0xFFF3EAD8);
        graphics.fill(left, top, left + tagW, top + 2, dark);
        graphics.fill(left, top + tagH - 2, left + tagW, top + tagH, dark);
        graphics.fill(left + tagW - 2, top, left + tagW, top + tagH, dark);
        // 穿孔 + 绳子
        graphics.fill(left + 4, cy - 1, left + 7, cy + 1, dark);
        int ropeEnd = Math.max(x + 1, left - 9);
        for (int i = 0; left + 3 - i >= ropeEnd; i++) {
            graphics.fill(left + 3 - i, cy - 1 - i / 3, left + 4 - i, cy - i / 3, dark);
        }
        // 箭头朝下
        int arrowX = cx + tagW / 8;
        int arrowTop = top + 3;
        int arrowBottom = top + tagH - 3;
        if (arrowBottom - arrowTop >= 5) {
            graphics.fill(arrowX - 1, arrowTop, arrowX + 1, arrowBottom - 3, 0xFFB03024);
            for (int i = 0; i < 3; i++) {
                graphics.fill(arrowX - 3 + i, arrowBottom - 3 + i, arrowX + 3 - i, arrowBottom - 2 + i,
                        0xFFB03024);
            }
        }
    }

    /** 产线事故/召回/停产：一顶安全帽，脚下一条黄黑警戒条。 */
    private static void drawHelmet(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int cx = x + w / 2;
        int baseY = y + h - 8;
        int half = Math.max(6, Math.min(14, w / 12));
        int top = Math.max(y + 3, baseY - half * 2);
        int rows = Math.max(3, baseY - top);
        for (int i = 0; i < rows; i++) {
            int grow = (int) (half * Math.sqrt((i + 1) / (double) rows));
            graphics.fill(cx - grow, top + i, cx + grow, top + i + 1, 0xFFE8B23C);
        }
        graphics.fill(cx - 1, top + 1, cx + 1, baseY - 2, 0xFFF4D476);
        graphics.fill(cx - half - 3, baseY - 2, cx + half + 3, baseY, dark);
        int stripeTop = y + h - 5;
        for (int sx = x + 1; sx < x + w - 1; sx++) {
            boolean black = ((sx - x) / 4) % 2 == 0;
            graphics.fill(sx, stripeTop, sx + 1, stripeTop + 4, black ? 0xFF2A2620 : 0xFFE0B040);
        }
    }

    /** 新品发售/年度发布/订单新高：一只系着红丝带的礼盒。 */
    private static void drawGift(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int cx = x + w / 2;
        int box = Math.max(12, Math.min(22, h - 12));
        int left = cx - box / 2;
        int top = y + h - box - 3;
        graphics.fill(left, top, left + box, top + box, mix(accent, 0xFFFFFFFF, 0.35F));
        graphics.fill(left, top, left + 1, top + box, dark);
        graphics.fill(left + box - 1, top, left + box, top + box, dark);
        graphics.fill(left, top + box - 1, left + box, top + box, dark);
        // 盒盖
        graphics.fill(left - 2, top - 4, left + box + 2, top, dark);
        // 十字丝带
        graphics.fill(cx - 1, top - 4, cx + 1, top + box, 0xFFB03024);
        graphics.fill(left, top + box / 2 - 1, left + box, top + box / 2 + 1, 0xFFB03024);
        // 蝴蝶结
        int bowY = Math.max(y + 1, top - 9);
        graphics.fill(cx - 1, bowY + 1, cx + 1, top - 4, 0xFFB03024);
        graphics.fill(cx - 6, bowY, cx - 1, bowY + 3, 0xFFB03024);
        graphics.fill(cx + 1, bowY, cx + 6, bowY + 3, 0xFFB03024);
        graphics.fill(x + 2, y + 3, x + 4, y + 4, 0x99FFFFFF);
        graphics.fill(x + w - 5, y + 5, x + w - 3, y + 6, 0x99FFFFFF);
    }

    /** 客服被打爆/成了热线：一台座机，听筒旁边甩出声波。 */
    private static void drawCall(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int cx = x + w / 2;
        int bodyW = Math.max(16, Math.min(34, w / 5));
        int bodyH = Math.max(10, h / 2);
        int left = cx - bodyW / 2;
        int top = y + h - bodyH - 4;
        fillRound(graphics, left, top, bodyW, bodyH, dark);
        // 听筒横在机身上
        graphics.fill(left - 3, top - 4, left + bodyW + 3, top - 1, mix(dark, 0xFF000000, 0.25F));
        graphics.fill(left - 3, top - 4, left + 2, top + 1, mix(dark, 0xFF000000, 0.25F));
        graphics.fill(left + bodyW - 2, top - 4, left + bodyW + 3, top + 1, mix(dark, 0xFF000000, 0.25F));
        // 拨号盘
        int dial = Math.max(4, bodyW / 3);
        fillRound(graphics, cx - dial / 2, top + 3, dial, dial, 0xFFF3EAD8);
        graphics.fill(cx - 1, top + 3 + dial / 2 - 1, cx + 1, top + 3 + dial / 2 + 1, dark);
        // 声波
        for (int ring = 1; ring <= 3; ring++) {
            int rx = left + bodyW + 6 + ring * 4;
            int ry = top + 3;
            if (rx + 2 > x + w) {
                break;
            }
            graphics.fill(rx, ry - ring * 2, rx + 1, ry + ring * 2, 0xCCB03024);
            graphics.fill(rx, ry - ring * 2, rx + 2, ry - ring * 2 + 1, 0xCCB03024);
            graphics.fill(rx, ry + ring * 2 - 1, rx + 2, ry + ring * 2, 0xCCB03024);
        }
    }

    /** 招聘启事/公告/说明书：一张带折角的便签，右边一支铅笔，旁边打了个勾。 */
    private static void drawMemo(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int cx = x + w / 2;
        int paperW = Math.max(16, Math.min(36, w / 5));
        int left = cx - paperW / 2;
        int top = y + 2;
        int bottom = y + h - 2;
        graphics.fill(left, top, left + paperW, bottom, 0xFFFBF6EA);
        graphics.fill(left + paperW - 5, top, left + paperW, top + 5, 0xFFE2D7BE);
        for (int line = top + 5; line + 1 < bottom - 2; line += 4) {
            int len = paperW - 8 - ((line / 4) % 3) * 3;
            int right = Math.min(left + paperW - 2, left + 2 + Math.max(6, len));
            if (right > left + 3) {
                graphics.fill(left + 2, line, right, line + 1, 0xAA2A2620);
            }
        }
        // 铅笔斜着搭在便签右下
        for (int i = 0; i < paperW / 2; i++) {
            int px = left + paperW + i;
            int py = bottom - 2 - i;
            if (px + 2 > x + w || py - 1 < y + 1) {
                break;
            }
            graphics.fill(px, py - 1, px + 2, py + 1, 0xFFE0B040);
        }
        // 左边一个绿勾：这活儿办完了
        int tickX = Math.max(x + 1, left - 9);
        int tickY = y + h / 2 - 2;
        for (int i = 0; i < 3; i++) {
            graphics.fill(tickX + i, tickY + 3 + i, tickX + i + 1, tickY + 5 + i, 0xFF2E7D53);
        }
        for (int i = 0; i < 5; i++) {
            graphics.fill(tickX + 3 + i, tickY + 5 - i, tickX + 4 + i, tickY + 7 - i, 0xFF2E7D53);
        }
    }

    /** CEO 空缺/交接空档：一把空着的办公椅。 */
    private static void drawChair(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int leather = mix(accent, 0xFF5A4632, 0.35F);
        int cx = x + w / 2;
        int backW = Math.max(8, Math.min(16, w / 14));
        int backTop = y + 2;
        int seatY = y + h - 12;
        int backH = Math.max(8, seatY - backTop - 6);
        fillRound(graphics, cx - backW, backTop, backW * 2, backH, leather);
        graphics.fill(cx - backW + 2, backTop + 2, cx - backW + 4, backTop + backH - 2, 0x44FFFFFF);
        fillRound(graphics, cx - backW - 2, seatY - 5, backW * 2 + 4, 6, dark);
        graphics.fill(cx - backW - 4, seatY - 8, cx - backW - 2, seatY - 2, dark);
        graphics.fill(cx + backW + 2, seatY - 8, cx + backW + 4, seatY - 2, dark);
        graphics.fill(cx - 1, seatY + 1, cx + 1, y + h - 4, dark);
        int footHalf = Math.max(6, backW);
        graphics.fill(cx - footHalf, y + h - 3, cx + footHalf, y + h - 2, dark);
        for (int i = -footHalf + 2; i < footHalf; i += 6) {
            graphics.fill(cx + i, y + h - 6, cx + i + 2, y + h - 3, dark);
        }
    }

    /** 雷击/突发事故：一朵雷云劈下一道锯齿状的闪电。 */
    private static void drawBolt(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.35F);
        int cx = x + w / 2;
        int cloudY = y + 2;
        int cloudW = Math.max(18, Math.min(40, w / 4));
        fillRound(graphics, cx - cloudW / 2, cloudY, cloudW, 8, dark);
        fillRound(graphics, cx - cloudW / 2 - 4, cloudY + 2, cloudW / 2, 6, dark);
        fillRound(graphics, cx + cloudW / 2 - 2, cloudY + 2, cloudW / 2, 6, dark);
        int top = cloudY + 8;
        int bottom = y + h - 2;
        int rows = Math.max(4, bottom - top);
        for (int i = 0; i < rows; i++) {
            int frac = i * 100 / rows;
            int offset;
            if (frac < 40) {
                offset = frac / 8;
            } else if (frac < 60) {
                offset = 5 - (frac - 40) / 8;
            } else {
                offset = (frac - 60) / 8 - 1;
            }
            int px = cx + offset - 1;
            graphics.fill(px, top + i, px + 3, top + i + 1, 0xFFFFE37A);
        }
        graphics.fill(cx + 2, Math.max(top, bottom - 3), cx + 4, bottom, 0xFFF0C24B);
    }

    /** 风水/玄学：一盆系着金饰的发财树。 */
    private static void drawTree(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int leaf = 0xFF2E7D53;
        int leafLight = 0xFF4FA06A;
        int cx = x + w / 2;
        int potTop = y + h - 8;
        graphics.fill(cx - 8, potTop, cx + 8, y + h - 1, 0xFFB5562E);
        graphics.fill(cx - 9, potTop, cx + 9, potTop + 2, 0xFF8A3F22);
        graphics.fill(cx - 1, Math.max(y + 3, potTop - 12), cx + 1, potTop, 0xFF6B4A2A);
        int[][] spots = {{cx, potTop - 12}, {cx - 7, potTop - 9}, {cx + 7, potTop - 9},
                {cx - 4, potTop - 15}, {cx + 4, potTop - 15}};
        for (int i = 0; i < spots.length; i++) {
            int lx = spots[i][0];
            int ly = Math.max(y + 4, spots[i][1]);
            fillRound(graphics, lx - 4, ly - 3, 8, 6, i % 2 == 0 ? leaf : leafLight);
        }
        graphics.fill(cx + 5, Math.max(y + 4, potTop - 6), cx + 7, Math.max(y + 6, potTop - 4), 0xFFE0B040);
    }

    /** 直播带货/官方账号走红：一台竖屏手机，画面中间一个播放键，旁边飘着爱心。 */
    private static void drawLive(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.55F);
        int cx = x + w / 2;
        int phoneH = Math.max(16, h - 6);
        int phoneW = Math.max(10, phoneH * 2 / 5);
        int left = cx - phoneW / 2;
        int top = y + 3;
        fillRound(graphics, left, top, phoneW, phoneH, dark);
        fillRound(graphics, left + 2, top + 3, phoneW - 4, Math.max(4, phoneH - 8), 0xFFF7F2E4);
        int tri = Math.max(3, phoneW / 3);
        int tx = cx;
        int ty = top + phoneH / 2 - 1;
        for (int i = 0; i < tri; i++) {
            graphics.fill(tx - tri / 2 + i, ty - tri / 2 + i, tx - tri / 2 + i + 1, ty + tri / 2 - i + 1,
                    0xFFB03024);
        }
        // 右侧飘着的爱心
        for (int i = 0; i < 3; i++) {
            int hx = left + phoneW + 6 + i * 5;
            int hy = top + 4 + i * 8;
            if (hx + 5 > x + w || hy + 4 > y + h) {
                continue;
            }
            graphics.fill(hx, hy, hx + 2, hy + 2, 0xFFB03024);
            graphics.fill(hx + 2, hy, hx + 4, hy + 2, 0xFFB03024);
            graphics.fill(hx + 1, hy + 2, hx + 3, hy + 4, 0xFFB03024);
        }
    }

    /** 年会演唱会/发布会：三束舞台灯打下来，中间立着一支麦克风。 */
    private static void drawStage(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int cx = x + w / 2;
        int floorY = y + h - 3;
        graphics.fill(x + 2, floorY, x + w - 2, floorY + 2, dark);
        for (int beam = 0; beam < 3; beam++) {
            int sx = x + w / 4 + beam * (w / 4);
            int spread = 3 + beam;
            for (int i = 0; i < floorY - y - 4; i++) {
                int half = spread / 2 + i / 6;
                int px = Math.max(x + 1, sx - half);
                int right = Math.min(x + w - 1, sx + half);
                if (right > px) {
                    graphics.fill(px, y + 3 + i, right, y + 4 + i, 0x33FFE37A);
                }
            }
        }
        int mTop = y + h / 4;
        fillRound(graphics, cx - 3, mTop, 6, 8, 0xFF2A2620);
        graphics.fill(cx - 1, mTop + 8, cx + 1, floorY - 3, 0xFF6E6557);
        graphics.fill(cx - 4, floorY - 4, cx + 4, floorY - 3, 0xFF2A2620);
    }

    /** 老板盯盘/办公室日常：一张办公桌，上面并排三块屏幕。 */
    private static void drawDesk(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.5F);
        int deskY = y + h - 6;
        int deskW = Math.max(24, Math.min(w / 2, 56));
        int left = x + w / 2 - deskW / 2;
        graphics.fill(left, deskY, left + deskW, deskY + 2, 0xFF6B4A2A);
        graphics.fill(left + 2, deskY + 2, left + 5, y + h - 1, dark);
        graphics.fill(left + deskW - 5, deskY + 2, left + deskW - 2, y + h - 1, dark);
        int screenW = Math.max(8, (deskW - 8) / 3);
        int screenH = Math.max(8, deskY - y - 8);
        for (int i = 0; i < 3; i++) {
            int sx = left + 2 + i * (screenW + 2);
            int sy = deskY - screenH - 1;
            graphics.fill(sx, sy, sx + screenW, deskY - 1, dark);
            graphics.fill(sx + 1, sy + 1, sx + screenW - 1, deskY - 3, i == 1 ? 0xFF6FA0D8 : 0xFF3E5C7C);
            for (int px = 2; px < screenW - 2; px++) {
                int py = sy + 3 + (px + i * 3) % 4 + (px / 3) % 3;
                if (py + 1 < deskY - 4) {
                    graphics.fill(sx + px, py, sx + px + 1, py + 1, 0xFF9BE07A);
                }
            }
        }
    }

    /** 安全漏洞/信息泄露：一把裂开的挂锁，旁边掉着碎片。 */
    private static void drawLock(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int dark = mix(accent, 0xFF000000, 0.45F);
        int metal = 0xFFB08A3A;
        int cx = x + w / 2;
        int bodyW = Math.max(14, Math.min(26, w / 6));
        int bodyH = Math.max(12, Math.min(20, h - 14));
        int left = cx - bodyW / 2;
        int top = y + h - bodyH - 3;
        int archH = Math.max(5, top - y - 6);
        graphics.fill(cx - bodyW / 3, top - archH, cx - bodyW / 3 + 2, top, metal);
        graphics.fill(cx + bodyW / 3 - 2, top - archH, cx + bodyW / 3, top, metal);
        graphics.fill(cx - bodyW / 3, top - archH, cx + bodyW / 3, top - archH + 2, metal);
        fillRound(graphics, left, top, bodyW, bodyH, metal);
        graphics.fill(cx - 1, top + bodyH / 2 - 1, cx + 1, top + bodyH / 2 + 3, dark);
        // 裂纹：从上缘一路劈到中间
        for (int i = 0; i < bodyH; i++) {
            int px = cx + (i % 3) - 1;
            graphics.fill(px, top + i, px + 1, top + i + 1, 0xFFF7F2E4);
        }
        graphics.fill(Math.max(x + 1, left - 6), top + bodyH - 2, Math.max(x + 3, left - 3),
                top + bodyH, mix(metal, 0xFF000000, 0.3F));
    }

    /** 业绩预警/大股东减持：一路走低的柱状图，末端一支红箭头朝下。 */
    private static void drawDrop(GuiGraphics graphics, int x, int y, int w, int h, int accent) {
        int down = mix(0xFFA3241A, accent, 0.15F);
        int baseY = y + h - 3;
        int bars = Math.max(4, Math.min(8, w / 26));
        int slot = Math.max(6, Math.min(14, Math.max(1, (w - 12) / bars)));
        int startX = x + w / 2 - slot * bars / 2;
        for (int i = 0; i < bars; i++) {
            int barH = Math.max(4, (h - 10) * (6 - i % 6) / 7);
            int bx = startX + i * slot;
            int by = baseY - barH;
            graphics.fill(bx, by, bx + Math.max(2, slot - 2), baseY, down);
            graphics.fill(bx, by, bx + Math.max(2, slot - 2), by + 1, mix(down, 0xFFFFFFFF, 0.3F));
        }
        int ax = startX + bars * slot + 3;
        if (ax + 6 <= x + w) {
            int arrowTop = y + 4;
            int arrowLen = Math.max(8, h - 12);
            graphics.fill(ax + 2, arrowTop, ax + 4, arrowTop + arrowLen, 0xFFB03024);
            int tip = arrowTop + arrowLen;
            for (int i = 0; i < 4; i++) {
                graphics.fill(ax + i, Math.min(y + h - 1, tip - 4 + i), ax + 6 - i,
                        Math.min(y + h, tip - 3 + i), 0xFFB03024);
            }
        }
    }

    /** 画一个带圆角的小矩形（胶囊、药片、车轮用）：四个角各削掉一小块。 */
    private static void fillRound(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        if (w <= 2 || h <= 2) {
            graphics.fill(x, y, x + w, y + h, color);
            return;
        }
        graphics.fill(x, y + 2, x + w, y + h - 2, color);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
        graphics.fill(x + 2, y, x + w - 2, y + h, color);
    }

    // ------------------------------------------------------------------ 工具

    /**
     * 事件 → 场景：先看具体是哪一条，再看事件属于哪一类，
     * 最后看它挂在哪个行业上（板块新闻按行业给图，未知事件也有一张对得上的图）。
     */
    private static Scene sceneOf(String eventId, String sectorId) {
        if (eventId == null || eventId.isEmpty()) {
            Scene bySector = sectorScene(sectorId);
            return bySector == null ? Scene.CHART : bySector;
        }
        if (eventId.startsWith("life_")) {
            if (eventId.contains("bankrupt") || eventId.contains("delist")) {
                return Scene.TOWER;
            }
            if (eventId.contains("ipo") || eventId.contains("relist") || eventId.contains("spinoff")) {
                return Scene.ROCKET;
            }
            if (eventId.contains("buyout")) {
                return Scene.HANDSHAKE;
            }
            return Scene.BUILDING;
        }
        // 具体到每一条的、比「按类别分」更贴切的画面：先查这张表
        Scene exact = exactScene(eventId);
        if (exact != null) {
            return exact;
        }
        MarketEvent event = MarketEvents.byId(eventId);
        if (event != null) {
            // 板块事件：先按它讲的行业来配图，比一律画木箱贴切得多
            if (event.sectorBound()) {
                Scene bySector = sectorScene(event.sector());
                if (bySector != null) {
                    return bySector;
                }
            }
            return switch (event.category()) {
                case HR -> Scene.PORTRAIT;
                case PRODUCT -> Scene.FACTORY;
                case FINANCE -> Scene.CHART;
                case PR -> Scene.MEGAPHONE;
                case FUN -> Scene.GLOBE;
                case SECTOR -> Scene.CRATES;
                case LISTING -> Scene.BUILDING;
            };
        }
        // 认不出来的事件：先按行业配图，再按 id 稳定地分一张，同一条新闻永远画同一张
        Scene bySector = sectorScene(sectorId);
        if (bySector != null) {
            return bySector;
        }
        Scene[] all = Scene.values();
        return all[Math.floorMod(eventId.hashCode(), all.length)];
    }

    /** 行业 → 现场感最强的那个画面（拿不到就返回 null，让调用方继续往下挑）。 */
    private static Scene sectorScene(String sectorId) {
        if (sectorId == null || sectorId.isEmpty()) {
            return null;
        }
        return switch (sectorId) {
            case "auto" -> Scene.CAR;
            case "aviation" -> Scene.PLANE;
            case "realestate" -> Scene.HOUSE;
            case "dining" -> Scene.BOWL;
            case "food" -> Scene.WHEAT;
            case "education" -> Scene.BOOK;
            case "medical" -> Scene.PILL;
            case "media", "entertainment" -> Scene.FILM;
            case "tech", "chip" -> Scene.SERVER;
            case "energy", "coal", "greenenergy" -> Scene.FIRE;
            case "cement" -> Scene.BUILDING;
            case "retail" -> Scene.SHOP;
            case "textile" -> Scene.CRATES;
            case "logistics" -> Scene.TRUCK;
            default -> null;
        };
    }

    /** 逐条映射：同是「公关」类，被罚和被夸当然不该用同一张图。 */
    private static Scene exactScene(String eventId) {
        return switch (eventId) {
            // 玩家活动 / 资金动向 / 市场情绪：一律用人群
            case "pl_01", "pl_02", "cap_in", "cap_out", "an_01", "an_02", "an_03", "an_06" -> Scene.CROWD;
            // 专家看多 / 旧帅再就业
            case "an_04" -> Scene.TROPHY;          // 券商上调评级
            case "an_05" -> Scene.MEGAPHONE;       // 学者公开反驳泡沫论
            case "hr_23" -> Scene.PORTRAIT;        // 旧 CEO 出山
            case "hr_ex" -> Scene.CHART;           // 旧东家股价受累
            case "hr_24" -> Scene.TROPHY;          // 股权激励
            // 新增事件配图
            case "pd_32" -> Scene.SHIP;            // 海外大单
            case "pd_33" -> Scene.TRUCK;           // 代工厂召回
            case "fi_44" -> Scene.LIGHT;           // 低息授信
            case "fi_45" -> Scene.MONEY;           // 高息发债
            case "pr_51" -> Scene.SHIELD;          // 政府扶持名单
            case "pr_52" -> Scene.MEGAPHONE;       // 代言人塌房
            case "fn_53" -> Scene.LIGHT;           // 员工视频走红
            case "fn_54" -> Scene.PAPER;           // 猫咬断服务器线
            case "sec_26" -> Scene.FLAG;           // 绿色能源补贴
            case "sec_27" -> Scene.FACTORY;        // 煤炭限价
            // 人事
            case "hr_06" -> Scene.GAVEL;          // 贪污被带走
            case "hr_10", "hr_05", "hr_14" -> Scene.CROWD;  // 董事会内斗 / 普调工资 / 全员涨薪
            case "hr_11", "hr_02", "hr_victim" -> Scene.HANDSHAKE; // 挖角 / 自立门户
            case "hr_21" -> Scene.PAPER;          // 引入外部董事
            case "hr_22" -> Scene.GAVEL;          // 管理层分歧被查
            // 产品
            case "pd_14", "pd_27" -> Scene.LAB;    // 新技术 / 关键验证
            case "pd_13", "pd_22" -> Scene.TRUCK;  // 供应链断裂 / 供应商失联
            case "pd_20" -> Scene.HANDSHAKE;       // 跨界联名
            case "pd_26", "pd_30" -> Scene.TRUCK;  // 追加订单 / 大客户供应链
            case "pd_31" -> Scene.PAPER;           // 交付延期被曝
            case "pd_19" -> Scene.MONEY;           // 获奖
            // 财务
            case "fi_23", "fi_25", "fi_35", "fi_39" -> Scene.HANDSHAKE; // 战投 / 收购 / 可转债 / 产业资本
            case "fi_21", "fi_29", "fi_31", "fi_37", "fi_40", "fi_41" -> Scene.MONEY; // 财报 / 补贴 / 理财 / 分红
            case "fi_26", "fi_38" -> Scene.GAVEL;  // 审计拒绝 / 被立案
            case "fi_24", "fi_32", "fi_36", "fi_42", "fi_43" -> Scene.GAVEL; // 违约 / 欠款 / 收紧授信
            case "fi_27" -> Scene.CROWD;           // 拆股引来散户
            case "fi_30" -> Scene.CRATES;          // 变卖资产
            // 公关
            case "pr_33" -> Scene.HANDSHAKE;       // 恶意收购完成
            case "pr_35", "pr_37", "pr_46" -> Scene.GAVEL; // 反垄断 / 广告违规 / 环保整改
            case "pr_38" -> Scene.FACTORY;         // 灾后停产
            case "pr_39" -> Scene.GLOBE;           // 汇率崩盘
            case "pr_40", "pr_48" -> Scene.PAPER;  // 代码被窃 / 信息泄露
            case "pr_36", "pr_43", "pr_44", "pr_49", "pr_50" -> Scene.PAPER; // 热梗 / 客服被问爆 / 口误
            case "pr_42" -> Scene.CHART;           // 商学院教科书
            case "pr_45", "pr_47" -> Scene.MONEY;  // 公益 / 专题报道
            // 趣味
            case "fn_41" -> Scene.MONEY;           // 挖到钻石矿
            case "fn_44" -> Scene.TRUCK;           // 下界物流枢纽
            case "fn_47" -> Scene.CROWD;           // 食堂成网红打卡点
            case "fn_49", "fn_51" -> Scene.CRATES; // 吉祥物走红 / 巨型标志
            case "fn_52" -> Scene.CROWD;           // 年会抽奖
            // 板块
            case "sec_01", "sec_07", "sec_08", "sec_15", "sec_16", "sec_20", "sec_21", "sec_25" -> Scene.TRUCK;
            case "sec_05", "sec_10", "sec_11", "sec_18", "sec_23" -> Scene.LAB;
            case "sec_12" -> Scene.MEGAPHONE;      // 爆款电影
            case "sec_13", "sec_19", "sec_22", "sec_24" -> Scene.CROWD;
            // 玩家里程碑 / 打脸事件
            case "pl_03", "pl_08" -> Scene.DUMP;     // 大股东清仓 / 全部持仓离场
            case "pl_04" -> Scene.BANK;              // 举债入市
            case "pl_05", "pl_06", "pl_07" -> Scene.CROWN; // 举牌 / 全资控股 / 扫货全市场
            case "an_07", "an_08" -> Scene.SLAP;     // 泡沫论被打脸 / 巨头改口
            // 新增随机事件配图
            case "hr_25", "hr_27" -> Scene.PARTY;
            case "hr_26" -> Scene.CROWD;
            case "pd_34", "pd_37" -> Scene.SHOP;
            case "pd_35" -> Scene.GAVEL;
            case "pd_36" -> Scene.TRUCK;
            case "fi_46", "fi_48" -> Scene.MONEY;
            case "fi_47" -> Scene.DUMP;
            case "fi_49", "pr_54", "pr_56" -> Scene.GAVEL;
            case "pr_53" -> Scene.PARTY;
            case "pr_55", "fn_55" -> Scene.PAPER;
            case "fn_56" -> Scene.CROWD;
            case "sec_28", "sec_31" -> Scene.LAB;
            case "sec_29" -> Scene.FACTORY;
            case "sec_30", "sec_35" -> Scene.BUILDING;
            case "sec_32", "sec_33" -> Scene.TRUCK;
            case "sec_34" -> Scene.SHOP;
            // 新增的行业新闻与随机事件
            case "sec_36" -> Scene.CRATES;         // 纺织出口订单回暖
            case "sec_37" -> Scene.WHEAT;          // 秋收减产、原料涨价
            case "sec_38" -> Scene.FILM;           // 黄金档收视夺冠
            case "sec_39" -> Scene.FILM;           // 影院淡季
            case "sec_40" -> Scene.PILL;           // 新药获批上市
            case "sec_41" -> Scene.BOOK;           // 课程报名爆满
            case "sec_42" -> Scene.BOWL;           // 招牌菜上美食榜
            case "sec_43" -> Scene.HOUSE;          // 新盘开盘售罄
            case "sec_44" -> Scene.CAR;            // 新车型订单破万
            case "sec_45" -> Scene.PLANE;          // 新航线开航
            case "sec_46" -> Scene.SERVER;         // 新一代芯片流片
            case "sec_47" -> Scene.FIRE;           // 矿区起火停产
            case "fi_50" -> Scene.KEY;             // 拿下低息授信
            case "fi_51" -> Scene.SCALES;          // 财务室资金被挪用
            case "pr_57" -> Scene.CAR;             // 老板违章被拍
            case "fn_57" -> Scene.SERVER;          // 员工偷用服务器
            case "fn_58" -> Scene.FIRE;            // 保安火场救人
            // 这一批新画面配上的事件（以前是落回「按类别一律用同一张」）
            case "fi_22" -> Scene.SEARCH;          // 做空机构狙击
            case "fi_28", "fi_33" -> Scene.DUMP;   // 大股东高位套现 / 大宗交易减持
            case "fi_34" -> Scene.DROP;            // 业绩预警
            case "fn_42" -> Scene.DESK;            // CEO 沉迷股市模拟器
            case "fn_43" -> Scene.CRATES;          // 苦力怕吉祥物周边卖光
            case "fn_45" -> Scene.FIRE;            // 发布会掉岩浆
            case "fn_46" -> Scene.LIVE;            // 官方账号表情包爆火
            case "fn_48" -> Scene.BOLT;            // 雕像被雷劈
            case "fn_50" -> Scene.TREE;            // 新办公室看风水
            case "hr_01" -> Scene.CHAIR;           // 明星 CEO 离职（位置先空着）
            case "hr_03" -> Scene.PORTRAIT;        // 新任 CEO 缺经验
            case "hr_04" -> Scene.CROWD;           // 技术团队集体跳槽
            case "hr_07" -> Scene.CROWD;           // 大规模裁员
            case "hr_08" -> Scene.MEGAPHONE;       // 创始人丑闻被抵制
            case "hr_09" -> Scene.TROPHY;          // 核心研发拿国际大奖
            case "hr_12" -> Scene.LIVE;            // CEO 直播带货
            case "hr_13" -> Scene.STAGE;           // 年会办成演唱会
            case "hr_15" -> Scene.MEMO;            // 招聘启事被群嘲
            case "hr_16" -> Scene.PORTRAIT;        // 老 CEO 回归掌舵
            case "hr_17" -> Scene.PORTRAIT;        // 新任 CEO 到任
            case "hr_18" -> Scene.CHAIR;           // CEO 位置空着，市场猜接班人
            case "hr_19" -> Scene.MONEY;           // 天价薪酬包
            case "hr_20" -> Scene.CHAIR;           // 三位元老同日退休
            case "pd_11" -> Scene.LOCK;            // 核心产品安全漏洞
            case "pd_12" -> Scene.GIFT;            // 新品发售首日破纪录
            case "pd_15" -> Scene.MEGAPHONE;       // 评测大 V 痛批翻车
            case "pd_16" -> Scene.GAVEL;           // 被指抄袭、侵权诉讼
            case "pd_17" -> Scene.FACTORY;         // 产能不足二手溢价
            case "pd_18" -> Scene.SERVER;          // 服务器大规模宕机
            case "pd_21" -> Scene.GIFT;            // 新包装被吐槽像山寨
            case "pd_23" -> Scene.MEMO;            // 说明书画反了步骤
            case "pd_24" -> Scene.CRATES;          // 老产品停产、最后一批清空
            case "pd_25" -> Scene.HELMET;          // 批次瑕疵紧急召回
            case "pd_28" -> Scene.HELMET;          // 产线事故全线停产
            case "pd_29" -> Scene.STAGE;           // 年度新品发布会
            case "pr_31" -> Scene.CHART;           // 对手颠覆性产品
            case "pr_32" -> Scene.TAG;             // 行业龙头打价格战
            case "pr_34" -> Scene.FLAG;            // 行业政策超级利好
            case "pr_41" -> Scene.PAPER;           // 董事长打瞌睡被拍
            case "sec_02" -> Scene.WHEAT;          // 棉花期货涨价
            case "sec_03" -> Scene.LIVE;           // 平台调整流量分成
            case "sec_04" -> Scene.HOUSE;          // 房贷利率下调、带看回升
            case "sec_06" -> Scene.BUILDING;       // 基建投资、水泥订单
            case "sec_09" -> Scene.LIGHT;          // 绿电集中投产
            case "sec_14" -> Scene.TAG;            // 电商价格战升级
            case "sec_17" -> Scene.FLAG;           // 教育政策利好落地
            default -> null;
        };
    }

    /** 行业 → 主色（和公司徽标的配色一致，报纸上看起来才是一家的）。 */
    private static int accentOf(String sectorId) {
        String sector = sectorId == null ? "" : sectorId;
        if (sector.isEmpty()) {
            return 0xFF6B5B3E;
        }
        return switch (sector) {
            case "tech", "chip", "telecom", "aviation" -> 0xFF2F5FA8;
            case "energy", "coal", "cement", "greenenergy" -> 0xFF2E7D53;
            case "realestate", "finance" -> 0xFF9A7217;
            case "media", "entertainment" -> 0xFF7A5296;
            case "food", "medical" -> 0xFFA8433A;
            case "retail", "dining", "auto" -> 0xFFB5562E;
            case "education", "textile" -> 0xFF4F6D8F;
            default -> 0xFF5C6470;
        };
    }

    /** 两个颜色按比例混合（ratio 是第二个颜色的占比）。 */
    private static int mix(int first, int second, float ratio) {
        float keep = 1.0F - Math.max(0.0F, Math.min(1.0F, ratio));
        float take = 1.0F - keep;
        int a = (int) (((first >>> 24) & 0xFF) * keep + ((second >>> 24) & 0xFF) * take);
        int r = (int) (((first >>> 16) & 0xFF) * keep + ((second >>> 16) & 0xFF) * take);
        int g = (int) (((first >>> 8) & 0xFF) * keep + ((second >>> 8) & 0xFF) * take);
        int b = (int) ((first & 0xFF) * keep + (second & 0xFF) * take);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** 一家公司的新闻配图画什么：只做一次，界面那边直接调。 */
    public static String caption(String stockId, String ceo, String fallback) {
        String name = Companies.known(stockId) ? NewsText.company(stockId) : fallback;
        String symbol = Companies.known(stockId) ? Companies.symbolOf(stockId) : "";
        StringBuilder out = new StringBuilder();
        if (name != null && !name.isEmpty()) {
            out.append(name);
        }
        if (ceo != null && !ceo.isBlank()) {
            out.append("  \u00B7  CEO ").append(ceo);
        }
        if (symbol != null && !symbol.isEmpty() && symbol.length() < 8) {
            out.append("  ").append(symbol);
        }
        return out.toString();
    }
}
