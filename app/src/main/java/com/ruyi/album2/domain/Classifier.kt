package com.ruyi.album2.domain

import java.util.Calendar

/** 规则引擎：来源 APP、截图、节日、离线城市逆地理。全部端侧、零网络。 */
object Classifier {

    private val CITIES: List<Triple<String, String, DoubleArray>> = listOf(
        Triple("北京", "北京", doubleArrayOf(39.9042, 116.4074)),
        Triple("上海", "上海", doubleArrayOf(31.2304, 121.4737)),
        Triple("天津", "天津", doubleArrayOf(39.3434, 117.3616)),
        Triple("重庆", "重庆", doubleArrayOf(29.5630, 106.5516)),
        Triple("广州", "广东", doubleArrayOf(23.1291, 113.2644)),
        Triple("深圳", "广东", doubleArrayOf(22.5431, 114.0579)),
        Triple("东莞", "广东", doubleArrayOf(23.0207, 113.7518)),
        Triple("佛山", "广东", doubleArrayOf(23.0218, 113.1214)),
        Triple("珠海", "广东", doubleArrayOf(22.2710, 113.5767)),
        Triple("杭州", "浙江", doubleArrayOf(30.2741, 120.1551)),
        Triple("宁波", "浙江", doubleArrayOf(29.8683, 121.5440)),
        Triple("温州", "浙江", doubleArrayOf(27.9941, 120.6994)),
        Triple("南京", "江苏", doubleArrayOf(32.0603, 118.7969)),
        Triple("苏州", "江苏", doubleArrayOf(31.2989, 120.5853)),
        Triple("无锡", "江苏", doubleArrayOf(31.4912, 120.3119)),
        Triple("常州", "江苏", doubleArrayOf(31.8107, 119.9736)),
        Triple("成都", "四川", doubleArrayOf(30.5728, 104.0668)),
        Triple("绵阳", "四川", doubleArrayOf(31.4671, 104.6795)),
        Triple("武汉", "湖北", doubleArrayOf(30.5928, 114.3055)),
        Triple("宜昌", "湖北", doubleArrayOf(30.6916, 111.2865)),
        Triple("长沙", "湖南", doubleArrayOf(28.2282, 112.9388)),
        Triple("常德", "湖南", doubleArrayOf(29.0522, 111.6926)),
        Triple("株洲", "湖南", doubleArrayOf(27.8275, 113.1339)),
        Triple("郑州", "河南", doubleArrayOf(34.7466, 113.6254)),
        Triple("洛阳", "河南", doubleArrayOf(34.6197, 112.4539)),
        Triple("西安", "陕西", doubleArrayOf(34.3416, 108.9398)),
        Triple("咸阳", "陕西", doubleArrayOf(34.3293, 108.7090)),
        Triple("济南", "山东", doubleArrayOf(36.6512, 117.1201)),
        Triple("青岛", "山东", doubleArrayOf(36.0671, 120.3826)),
        Triple("烟台", "山东", doubleArrayOf(37.4636, 121.4479)),
        Triple("合肥", "安徽", doubleArrayOf(31.8206, 117.2272)),
        Triple("芜湖", "安徽", doubleArrayOf(31.3523, 118.3905)),
        Triple("福州", "福建", doubleArrayOf(26.0745, 119.2965)),
        Triple("厦门", "福建", doubleArrayOf(24.4798, 118.0894)),
        Triple("泉州", "福建", doubleArrayOf(24.8742, 118.6757)),
        Triple("南昌", "江西", doubleArrayOf(28.6829, 115.8582)),
        Triple("九江", "江西", doubleArrayOf(29.7126, 116.0023)),
        Triple("昆明", "云南", doubleArrayOf(25.0389, 102.7183)),
        Triple("大理", "云南", doubleArrayOf(25.6065, 100.2676)),
        Triple("丽江", "云南", doubleArrayOf(26.8721, 100.2327)),
        Triple("贵阳", "贵州", doubleArrayOf(26.6470, 106.6302)),
        Triple("南宁", "广西", doubleArrayOf(22.8170, 108.3669)),
        Triple("桂林", "广西", doubleArrayOf(25.2736, 110.2900)),
        Triple("海口", "海南", doubleArrayOf(20.0442, 110.1999)),
        Triple("三亚", "海南", doubleArrayOf(18.2528, 109.5119)),
        Triple("沈阳", "辽宁", doubleArrayOf(41.8057, 123.4315)),
        Triple("大连", "辽宁", doubleArrayOf(38.9140, 121.6147)),
        Triple("长春", "吉林", doubleArrayOf(43.8171, 125.3235)),
        Triple("哈尔滨", "黑龙江", doubleArrayOf(45.8038, 126.5349)),
        Triple("石家庄", "河北", doubleArrayOf(38.0428, 114.5149)),
        Triple("太原", "山西", doubleArrayOf(37.8706, 112.5489)),
        Triple("呼和浩特", "内蒙古", doubleArrayOf(40.8426, 111.7492)),
        Triple("兰州", "甘肃", doubleArrayOf(36.0611, 103.8343)),
        Triple("西宁", "青海", doubleArrayOf(36.6171, 101.7782)),
        Triple("银川", "宁夏", doubleArrayOf(38.4872, 106.2309)),
        Triple("乌鲁木齐", "新疆", doubleArrayOf(43.8256, 87.6168)),
        Triple("拉萨", "西藏", doubleArrayOf(29.6520, 91.1721)),
        Triple("香港", "中国香港", doubleArrayOf(22.3193, 114.1694)),
        Triple("澳门", "中国澳门", doubleArrayOf(22.1987, 113.5439)),
        Triple("台北", "中国台湾", doubleArrayOf(25.0330, 121.5654))
    )

    /** 离线逆地理：返回最近城市（省市两级）。距离阈值 200km 外的判为"其他"。 */
    fun locate(lat: Double, lng: Double): Pair<String, String> {
        if (lat == 0.0 && lng == 0.0) return "" to ""
        var best: Triple<String, String, DoubleArray>? = null
        var bestD = Double.MAX_VALUE
        for (c in CITIES) {
            val dLat = (lat - c.third[0]) * 111.0
            val dLng = (lng - c.third[1]) * 111.0 * Math.cos(Math.toRadians(lat))
            val d = dLat * dLat + dLng * dLng
            if (d < bestD) { bestD = d; best = c }
        }
        val b = best ?: return "" to ""
        return if (bestD > 200.0 * 200.0) "" to "" else b.first to b.second
    }

    private val SOURCE_RULES = listOf(
        "WeiXin" to "微信", "weixin" to "微信", "WeChat" to "微信", "MM出口" to "微信",
        "QQ" to "QQ", "TIM" to "QQ",
        "Screenshots" to "截屏", "screenshot" to "截屏", "截屏" to "截屏", "截图" to "截屏",
        "Camera" to "相机", "camera" to "相机", "DCIM" to "相机",
        "Download" to "下载", "Downloads" to "下载", "浏览器" to "浏览器",
        "DingTalk" to "钉钉", "Alipay" to "支付宝", "Taobao" to "淘宝",
        "JD" to "京东", "Baidu" to "百度", "netease" to "网易",
        "PickPic" to "其他APP", "Tencent" to "腾讯"
    )

    fun source(path: String, owner: String? = null): String {
        if (!owner.isNullOrBlank() && owner != "android") return owner
        for ((k, v) in SOURCE_RULES) if (path.contains(k, ignoreCase = true)) return v
        return when {
            path.contains("/Pictures/", true) -> "其他APP"
            path.contains("/DCIM/", true) -> "相机"
            else -> "未知来源"
        }
    }

    fun isScreenshot(path: String, name: String): Boolean {
        val n = name.lowercase()
        return path.contains("screenshot", true) || path.contains("截屏", true) ||
            path.contains("截图", true) || n.startsWith("screenshot") ||
            n.startsWith("img_") && n.contains("screen")
    }

    private val FESTIVALS = mapOf(
        "0101" to "元旦", "0214" to "情人节", "0308" to "妇女节", "0401" to "愚人节",
        "0501" to "劳动节", "0601" to "儿童节", "0701" to "建党节", "0801" to "建军节",
        "0910" to "教师节", "1001" to "国庆节", "1224" to "平安夜", "1225" to "圣诞节"
    )

    fun festival(tsSec: Long): String {
        if (tsSec <= 0) return ""
        val c = Calendar.getInstance().apply { timeInMillis = tsSec * 1000 }
        val md = "%02d%02d".format(c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        return FESTIVALS[md] ?: ""
    }

    /** 相对时间段：用于发现页"上周/上个月"聚合。 */
    fun timeBucket(tsSec: Long, nowSec: Long = System.currentTimeMillis() / 1000): String {
        if (tsSec <= 0) return "更早"
        val day = 86400L
        val diff = (nowSec - tsSec) / day
        return when {
            diff < 0 -> "未来"
            diff < 1 -> "今天"
            diff < 2 -> "昨天"
            diff < 7 -> "本周"
            diff < 14 -> "上周"
            diff < 31 -> "本月"
            diff < 62 -> "上个月"
            else -> "更早"
        }
    }
}
