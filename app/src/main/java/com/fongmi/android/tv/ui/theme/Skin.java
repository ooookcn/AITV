package com.fongmi.android.tv.ui.theme;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.utils.ResUtil;

/**
 * 双端共享的皮肤色板：默认 + 7 套命名皮肤。
 * 手机端通过 Material DynamicColors（source = accent）实现全局着色；
 * TV 端的 TvSkin 绘制器与本类前 6 套色值保持一致。
 */
public class Skin {

    public static final int DEFAULT = 0;
    public static final int GOLD = 1;
    public static final int CYBER = 2;
    public static final int AURORA = 3;
    public static final int JADE = 4;
    public static final int AMETHYST = 5;
    public static final int CRIMSON = 6;
    public static final int OCEAN = 7;
    public static final int COUNT = 8;

    private static final Skin[] ALL = new Skin[COUNT];

    public final int id;
    public final int nameRes;
    public final int accent;
    public final int accent2;
    public final int onAccent;
    public final int text;
    public final int muted;
    public final int[] gradient;
    public final int bgTop;
    public final int bgBottom;
    public final int glow;
    public final int panel;
    public final int panelStroke;
    public final int previewBg;
    /** 分类 tab / 播放键等胶囊圆角（dp）；赛博为切角多边形 */
    public final float tabRadiusDp;
    /** Banner 圆角（dp） */
    public final float bannerRadiusDp;
    /** 赛博霓虹：切角签名 */
    public final boolean chamfer;
    /** 翡翠墨韵：衬线字体签名 */
    public final boolean serif;
    public final boolean isDefault;

    public static Skin get() {
        return of(Setting.getSkin());
    }

    public static Skin of(int id) {
        if (id < 0 || id >= COUNT) id = DEFAULT;
        if (ALL[id] == null) ALL[id] = new Skin(id);
        return ALL[id];
    }

    public static String name(int id) {
        return ResUtil.getString(of(id).nameRes);
    }

    private Skin(int id) {
        this.id = id;
        this.isDefault = id == DEFAULT;
        switch (id) {
            case GOLD:
                nameRes = R.string.skin_gold;
                accent = 0xFFE6C36B;
                accent2 = 0xFF9C7A24;
                onAccent = 0xFF241A08;
                text = 0xFFF6ECD4;
                muted = 0xFFB4A381;
                gradient = new int[]{0xFFF7E8BD, 0xFFD4AF37, 0xFF9C7A24};
                bgTop = 0xFF0C0906;
                bgBottom = 0xFF070503;
                glow = 0xFFD4AF37;
                panel = 0xF2181308;
                panelStroke = 0x55DFB450;
                previewBg = 0xFF151008;
                tabRadiusDp = 6;
                bannerRadiusDp = 6;
                chamfer = false;
                serif = false;
                break;
            case CYBER:
                nameRes = R.string.skin_cyber;
                accent = 0xFF27E6FF;
                accent2 = 0xFFFF3DB7;
                onAccent = 0xFF04060E;
                text = 0xFFEAF6FF;
                muted = 0xFF8293BB;
                gradient = new int[]{0xFF27E6FF, 0xFF3A7BFF, 0xFFFF3DB7};
                bgTop = 0xFF060812;
                bgBottom = 0xFF0A1430;
                glow = 0xFF2E8BFF;
                panel = 0xF20A0E22;
                panelStroke = 0xCC27E6FF;
                previewBg = 0xFF0A1026;
                tabRadiusDp = 2;
                bannerRadiusDp = 2;
                chamfer = true;
                serif = false;
                break;
            case AURORA:
                nameRes = R.string.skin_aurora;
                accent = 0xFF7CC8FF;
                accent2 = 0xFFB98CFF;
                onAccent = 0xFF06203A;
                text = 0xFFF6F9FF;
                muted = 0xFFA9BADD;
                gradient = new int[]{0xFF7CF0D4, 0xFF5AA9FF, 0xFFB98CFF};
                bgTop = 0xFF080D1C;
                bgBottom = 0xFF0A1228;
                glow = 0xFF5AA9FF;
                panel = 0xE6131C38;
                panelStroke = 0x66FFFFFF;
                previewBg = 0xFF101B36;
                tabRadiusDp = 99;
                bannerRadiusDp = 22;
                chamfer = false;
                serif = false;
                break;
            case JADE:
                nameRes = R.string.skin_jade;
                accent = 0xFF3FD8A6;
                accent2 = 0xFFD98E4B;
                onAccent = 0xFF06231A;
                text = 0xFFE8F2EA;
                muted = 0xFF97AE9F;
                gradient = new int[]{0xFF7DF2C8, 0xFF16A879, 0xFFD98E4B};
                bgTop = 0xFF0B1410;
                bgBottom = 0xFF080F0B;
                glow = 0xFF2FB384;
                panel = 0xF20E1813;
                panelStroke = 0x553FD8A6;
                previewBg = 0xFF0F1B14;
                tabRadiusDp = 5;
                bannerRadiusDp = 11;
                chamfer = false;
                serif = true;
                break;
            case AMETHYST:
                nameRes = R.string.skin_amethyst;
                accent = 0xFFB59BFF;
                accent2 = 0xFFF0A86B;
                onAccent = 0xFF1B0B33;
                text = 0xFFF3ECFF;
                muted = 0xFFB4A5D2;
                gradient = new int[]{0xFFE9B8FF, 0xFF9B6BFF, 0xFFF0A86B};
                bgTop = 0xFF110920;
                bgBottom = 0xFF180E2B;
                glow = 0xFF9B6BFF;
                panel = 0xF2170E2A;
                panelStroke = 0x55B59BFF;
                previewBg = 0xFF1A1132;
                tabRadiusDp = 99;
                bannerRadiusDp = 16;
                chamfer = false;
                serif = false;
                break;
            case CRIMSON:
                nameRes = R.string.skin_crimson;
                accent = 0xFFFF5A6E;
                accent2 = 0xFFFF9A4D;
                onAccent = 0xFF2A0608;
                text = 0xFFFFECEF;
                muted = 0xFFC39AA0;
                gradient = new int[]{0xFFFFC26B, 0xFFFF4D6D, 0xFFC81D5E};
                bgTop = 0xFF18060B;
                bgBottom = 0xFF0E0408;
                glow = 0xFFFF4D6D;
                panel = 0xF2220E16;
                panelStroke = 0x55FF5A6E;
                previewBg = 0xFF200A10;
                tabRadiusDp = 99;
                bannerRadiusDp = 16;
                chamfer = false;
                serif = false;
                break;
            case OCEAN:
                nameRes = R.string.skin_ocean;
                accent = 0xFF38B6FF;
                accent2 = 0xFF2DE2C0;
                onAccent = 0xFF04222E;
                text = 0xFFEAF7FF;
                muted = 0xFF8FB0C4;
                gradient = new int[]{0xFF6FE3FF, 0xFF2E86FF, 0xFF0B59C9};
                bgTop = 0xFF05101E;
                bgBottom = 0xFF030A14;
                glow = 0xFF2E86FF;
                panel = 0xF20A1828;
                panelStroke = 0x5538B6FF;
                previewBg = 0xFF081628;
                tabRadiusDp = 99;
                bannerRadiusDp = 18;
                chamfer = false;
                serif = false;
                break;
            default:
                nameRes = R.string.skin_default;
                accent = 0xFFFFEB3B;
                accent2 = 0xFFF9A825;
                onAccent = 0xFF1C1C00;
                text = 0xFFFFFFFF;
                muted = 0xFFEDEDED;
                gradient = new int[]{0xFFFFF59D, 0xFFFDD835, 0xFFF9A825};
                bgTop = 0xFF101010;
                bgBottom = 0xFF050505;
                glow = 0;
                panel = 0xF2121212;
                panelStroke = 0x33FFFFFF;
                previewBg = 0xFF141414;
                tabRadiusDp = 99;
                bannerRadiusDp = 16;
                chamfer = false;
                serif = false;
                break;
        }
    }

    public String name() {
        return ResUtil.getString(nameRes);
    }
}
