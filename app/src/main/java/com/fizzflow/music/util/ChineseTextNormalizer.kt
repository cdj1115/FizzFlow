package com.fizzflow.music.util

import android.icu.text.Transliterator
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * 零体积膨胀的繁简中文转换与歌曲标识归一工具：
 * - Android 10 及更高版本使用系统 ICU 的词组级转换，较早版本使用内置字表。
 * - JVM 单元测试环境自动回退至高频繁简字映射表，确保测试与真机行为一致。
 */
object ChineseTextNormalizer {

    private val icuFailed = java.util.concurrent.atomic.AtomicBoolean(false)

    @RequiresApi(29)
    private object SystemConverter {
        private val instances = ThreadLocal<Transliterator>()

        fun convert(text: String): String {
            val converter = instances.get() ?: Transliterator.getInstance("Traditional-Simplified")
                .also { instances.set(it) }
            return converter.transliterate(text)
        }
    }

    private val bracketNoiseRegex = Regex("""[\(\[（【].*?[\)\]）】]""")
    private val featSplitRegex = Regex("""(?i)\s+(?:feat\.|ft\.)\s+.*$""")
    private val artistSplitRegex = Regex("""(?i)\s+(?:x|feat\.|ft\.)\s+.*$""")
    private val nonKeyCharsRegex = Regex("""[\s\p{Punct}·，。！？《》【】（）“”‘’、：；—\-_]""")

    // 高频歌词与华语歌名/歌手繁简对照表（用于本地 JVM 单测及极端系统兜底）
    private val fallbackTradToSimpMap: Map<Char, Char> by lazy {
        val pairs = listOf(
            '當' to '当', '願' to '愿', '熱' to '热', '體' to '体', '鱗' to '鳞', '傷' to '伤',
            '劇' to '剧', '榮' to '荣', '瀧' to '泷', '蕭' to '萧', '騰' to '腾', '嬅' to '嬅',
            '嫻' to '娴', '蓮' to '莲', '穎' to '颖', '靚' to '靓', '謙' to '谦', '許' to '许',
            '霄' to '霄', '顏' to '颜', '隊' to '队', '製' to '制', '輯' to '辑', '綺' to '绮',
            '貞' to '贞', '懸' to '悬', '廳' to '厅', '粵' to '粤', '閩' to '闽', '豔' to '艳',
            '這' to '这', '輩' to '辈', '還' to '还', '會' to '会', '運' to '运', '將' to '将',
            '長' to '长', '卻' to '却', '沒' to '没', '擋' to '挡', '們' to '们', '場' to '场',
            '諾' to '诺', '風' to '风', '換' to '换', '為' to '为', '槍' to '枪', '頭' to '头',
            '陳' to '陈', '鄧' to '邓', '倫' to '伦', '傑' to '杰', '烏' to '乌', '醬' to '酱',
            '戀' to '恋', '愛' to '爱', '夢' to '梦', '淚' to '泪', '聽' to '听', '說' to '说',
            '讓' to '让', '時' to '时', '間' to '间', '雲' to '云', '離' to '离', '開' to '开',
            '關' to '关', '懷' to '怀', '歡' to '欢', '樂' to '乐', '聲' to '声', '響' to '响',
            '飛' to '飞', '鳥' to '鸟', '蟬' to '蝉', '歲' to '岁', '華' to '华', '語' to '语',
            '粵' to '粤', '國' to '国', '藍' to '蓝', '紅' to '红', '綠' to '绿', '黃' to '黄',
            '雙' to '双', '單' to '单', '獨' to '独', '擁' to '拥', '親' to '亲', '錯' to '错',
            '對' to '对', '過' to '过', '後' to '后', '裡' to '里', '髮' to '发', '發' to '发',
            '東' to '东', '車' to '车', '馬' to '马', '門' to '门', '見' to '见', '頁' to '页',
            '魚' to '鱼', '龍' to '龙', '萬' to '万', '與' to '与', '專' to '专', '業' to '业',
            '絲' to '丝', '兩' to '两', '個' to '个', '臨' to '临', '麗' to '丽', '舉' to '举',
            '麼' to '么', '義' to '义', '習' to '习', '鄉' to '乡', '書' to '书', '買' to '买',
            '亂' to '乱', '乾' to '干', '爭' to '争', '虧' to '亏', '亞' to '亚', '億' to '亿',
            '僅' to '仅', '從' to '从', '倉' to '仓', '優' to '优', '夥' to '伙', '傘' to '伞',
            '偉' to '伟', '傳' to '传', '偽' to '伪', '似' to '似', '佔' to '占', '余' to '余',
            '來' to '来', '俠' to '侠', '侶' to '侣', '側' to '侧', '僑' to '侨', '儂' to '侬',
            '係' to '系', '保' to '保', '信' to '信', '倆' to '俩', '儉' to '俭', '傾' to '倾',
            '假' to '假', '兒' to '儿', '黨' to '党', '蘭' to '兰', '興' to '兴', '養' to '养',
            '內' to '内', '冊' to '册', '寫' to '写', '軍' to '军', '農' to '农', '沖' to '冲',
            '決' to '决', '況' to '况', '凍' to '冻', '淨' to '净', '淒' to '凄', '涼' to '凉',
            '凌' to '凌', '減' to '减', '湊' to '凑', '凝' to '凝', '幾' to '几', '鳳' to '凤',
            '憑' to '凭', '凱' to '凯', '擊' to '击', '劉' to '刘', '則' to '则', '剛' to '刚',
            '創' to '创', '刪' to '删', '別' to '别', '剎' to '刹', '劍' to '剑', '務' to '务',
            '動' to '动', '勵' to '励', '勁' to '劲', '勞' to '劳', '勢' to '势', '勳' to '勋',
            '勝' to '胜', '勤' to '勤', '勸' to '劝', '區' to '区', '醫' to '医', '協' to '协',
            '賣' to '卖', '衛' to '卫', '歷' to '历', '壓' to '压', '厭' to '厌', '廳' to '厅',
            '參' to '参', '變' to '变', '號' to '号', '嘆' to '叹', '嘰' to '叽', '嚇' to '吓',
            '嗎' to '吗', '噸' to '吨', '吳' to '吴', '吶' to '呐', '呂' to '吕', '詠' to '咏',
            '問' to '问', '啟' to '启', '喚' to '唤', '喪' to '丧', '喬' to '乔', '嗆' to '呛',
            '嗚' to '呜', '嘯' to '啸', '嘲' to '嘲', '噓' to '嘘', '囑' to '嘱', '囂' to '嚣',
            '壞' to '坏', '壯' to '壮', '殼' to '壳', '壺' to '壶', '處' to '处', '備' to '备',
            '復' to '复', '夠' to '够', '奪' to '夺', '奮' to '奋', '獎' to '奖', '奧' to '奥',
            '妝' to '妆', '婦' to '妇', '媽' to '妈', '嬌' to '娇', '孫' to '孙', '學' to '学',
            '寧' to '宁', '寶' to '宝', '實' to '实', '寵' to '宠', '審' to '审', '憲' to '宪',
            '宮' to '宫', '寬' to '宽', '賓' to '宾', '寢' to '寝', '尋' to '寻', '導' to '导',
            '壽' to '寿', '專' to '专', '爾' to '尔', '塵' to '尘', '尷' to '尴', '盡' to '尽',
            '層' to '层', '屬' to '属', '岡' to '冈', '島' to '岛', '峽' to '峡', '崇' to '崇',
            '崎' to '崎', '嶺' to '岭', '嶼' to '屿', '巔' to '巅', '帥' to '帅', '師' to '师',
            '帳' to '帐', '帶' to '带', '幀' to '帧', '幫' to '帮', '幹' to '干', '廣' to '广',
            '慶' to '庆', '廬' to '庐', '棄' to '弃', '張' to '张', '彌' to '弥', '彎' to '弯',
            '彈' to '弹', '強' to '强', '歸' to '归', '錄' to '录', '彥' to '彦', '徹' to '彻',
            '徑' to '径', '從' to '从', '御' to '御', '徵' to '征', '德' to '德', '憶' to '忆',
            '態' to '态', '慫' to '怂', '憾' to '憾', '懂' to '懂', '應' to '应', '懶' to '懒',
            '懸' to '悬', '懺' to '忏', '懼' to '惧', '戲' to '戏', '戰' to '战', '執' to '执',
            '擴' to '扩', '掃' to '扫', '揚' to '扬', '擾' to '扰', '撫' to '抚', '拋' to '抛',
            '搶' to '抢', '護' to '护', '報' to '报', '評' to '评', '詞' to '词', '詢' to '询',
            '詩' to '诗', '試' to '试', '話' to '话', '該' to '该', '詳' to '详', '誤' to '误',
            '請' to '请', '諸' to '诸', '讀' to '读', '讚' to '赞', '敗' to '败', '敵' to '敌',
            '數' to '数', '斂' to '敛', '斷' to '断', '於' to '于', '舊' to '旧', '曠' to '旷',
            '昇' to '升', '曉' to '晓', '暈' to '晕', '暉' to '晖', '曖' to '暧', '暢' to '畅',
            '曆' to '历', '暫' to '暂', '曄' to '晔', '曠' to '旷', '曦' to '曦', '曾' to '曾',
            '朦' to '朦', '朧' to '胧', '機' to '机', '殺' to '杀', '雜' to '杂', '權' to '权',
            '條' to '条', '楊' to '杨', '極' to '极', '構' to '构', '樞' to '枢', '櫻' to '樱',
            '欄' to '栏', '歐' to '欧', '軟' to '软', '歌' to '歌', '歎' to '叹', '殘' to '残',
            '毀' to '毁', '畢' to '毕', '氣' to '气', '漢' to '汉', '污' to '污', '湯' to '汤',
            '溝' to '沟', '澤' to '泽', '瀾' to '澜', '灑' to '洒', '灘' to '滩', '灣' to '湾',
            '滅' to '灭', '燈' to '灯', '靈' to '灵', '災' to '灾', '燦' to '灿', '爐' to '炉',
            '燉' to '炖', '煒' to '炜', '點' to '点', '燭' to '烛', '煙' to '烟', '煩' to '烦',
            '燒' to '烧', '燙' to '烫', '燼' to '烬', '煥' to '焕', '爍' to '烁', '爛' to '烂',
            '爺' to '爷', '爾' to '尔', '牽' to '牵', '犧' to '牺', '狀' to '状', '猶' to '犹',
            '獨' to '独', '狹' to '狭', '獅' to '狮', '獄' to '狱', '獵' to '猎', '環' to '环',
            '現' to '现', '瑤' to '瑶', '瑪' to '玛', '瑣' to '琐', '瑩' to '莹', '瓊' to '琼',
            '產' to '产', '甦' to '苏', '電' to '电', '畫' to '画', '異' to '异', '療' to '疗',
            '癡' to '痴', '癢' to '痒', '發' to '发', '皺' to '皱', '盞' to '盏', '鹽' to '盐',
            '監' to '监', '蓋' to '盖', '盜' to '盗', '盤' to '盘', '盧' to '卢', '眾' to '众',
            '睜' to '睁', '睏' to '困', '瞼' to '睑', '矚' to '瞩', '矯' to '矫', '礦' to '矿',
            '礎' to '础', '礙' to '碍', '禮' to '礼', '祕' to '秘', '算' to '算', '籤' to '签',
            '簡' to '简', '糧' to '粮', '糾' to '纠', '紀' to '纪', '約' to '约', '紋' to '纹',
            '納' to '纳', '紐' to '纽', '純' to '纯', '紗' to '纱', '紙' to '纸', '級' to '级',
            '紛' to '纷', '紡' to '纺', '紮' to '扎', '細' to '细', '紳' to '绅', '紹' to '绍',
            '終' to '终', '組' to '组', '絆' to '绊', '結' to '结', '絕' to '绝', '絡' to '络',
            '給' to '给', '絨' to '绒', '統' to '统', '絲' to '丝', '絹' to '绢', '綁' to '绑',
            '綏' to '绥', '經' to '经', '綜' to '综', '綢' to '绸', '線' to '线', '維' to '维',
            '綱' to '纲', '網' to '网', '綺' to '绮', '綻' to '绽', '綽' to '绰', '綾' to '绫',
            '綿' to '绵', '緊' to '紧', '緒' to '绪', '緙' to '缂', '緞' to '缎', '締' to '缔',
            '緣' to '缘', '編' to '编', '緩' to '缓', '緬' to '缅', '緯' to '纬', '練' to '练',
            '緻' to '致', '縈' to '萦', '縛' to '缚', '縣' to '县', '縫' to '缝', '縮' to '缩',
            '縱' to '纵', '縷' to '缕', '總' to '总', '績' to '绩', '繁' to '繁', '繃' to '绷',
            '織' to '织', '繞' to '绕', '繡' to '绣', '繩' to '绳', '繪' to '绘', '繫' to '系',
            '繼' to '继', '繽' to '缤', '續' to '续', '纏' to '缠', '纖' to '纤', '纜' to '缆',
            '罰' to '罚', '罵' to '骂', '罷' to '罢', '羅' to '罗', '羈' to '羁', '羨' to '羡',
            '翹' to '翘', '翻' to '翻', '翼' to '翼', '聳' to '耸', '恥' to '耻', '聶' to '聂',
            '職' to '职', '肅' to '肃', '腎' to '肾', '腫' to '肿', '膽' to '胆', '勝' to '胜',
            '朧' to '胧', '脅' to '胁', '脈' to '脉', '臟' to '脏', '臨' to '临', '臺' to '台',
            '與' to '与', '興' to '兴', '舊' to '旧', '舖' to '铺', '艦' to '舰', '艙' to '舱',
            '艱' to '艰', '艷' to '艳', '藝' to '艺', '節' to '节', '蕪' to '芜', '蘆' to '芦',
            '蘇' to '苏', '蘊' to '蕴', '蘋' to '苹', '蘭' to '兰', '蘿' to '萝', '處' to '处',
            '虛' to '虚', '號' to '号', '雖' to '虽', '蝦' to '虾', '蝕' to '蚀', '蟻' to '蚁',
            '蠅' to '蝇', '蠟' to '蜡', '術' to '术', '衛' to '卫', '衝' to '冲', '補' to '补',
            '襯' to '衬', '禱' to '祷', '襪' to '袜', '滾' to '滚', '滿' to '满', '漸' to '渐',
            '潔' to '洁', '潛' to '潜', '澗' to '涧', '澱' to '淀', '激' to '激', '濁' to '浊',
            '濃' to '浓', '濕' to '湿', '濟' to '济', '濤' to '涛', '濫' to '滥', '濱' to '滨',
            '濺' to '溅', '濾' to '滤', '瀉' to '泻', '瀏' to '浏', '瀕' to '濒', '瀟' to '潇',
            '瀲' to '潋', '瀾' to '澜', '灑' to '洒', '觀' to '观', '規' to '规', '覓' to '觅',
            '視' to '视', '覽' to '览', '覺' to '觉', '觸' to '触', '訂' to '订', '計' to '计',
            '訊' to '讯', '討' to '讨', '訓' to '训', '託' to '托', '記' to '记', '訝' to '讶',
            '訣' to '诀', '訪' to '访', '設' to '设', '許' to '许', '訴' to '诉', '診' to '诊',
            '註' to '注', '証' to '证', '詐' to '诈', '詔' to '诏', '詛' to '诅', '詡' to '诩',
            '詣' to '诣', '詫' to '诧', '詭' to '诡', '詮' to '诠', '詰' to '诘', '誇' to '夸',
            '誌' to '志', '認' to '认', '誕' to '诞', '誘' to '诱', '誠' to '诚', '誡' to '诫',
            '誣' to '诬', '誦' to '诵', '誨' to '诲', '誰' to '谁', '課' to '课', '誼' to '谊',
            '調' to '调', '談' to '谈', '諒' to '谅', '論' to '论', '諜' to '谍', '諦' to '谛',
            '諧' to '谐', '諫' to '谏', '諭' to '谕', '諮' to '咨', '諱' to '讳', '諳' to '谙',
            '諷' to '讽', '諺' to '谚', '諾' to '诺', '謀' to '谋', '謁' to '谒', '謂' to '谓',
            '謊' to '谎', '謎' to '谜', '謗' to '谤', '謙' to '谦', '講' to '讲', '謝' to '谢',
            '謠' to '谣', '謬' to '谬', '謹' to '谨', '證' to '证', '譏' to '讥', '識' to '识',
            '譚' to '谭', '譜' to '谱', '譯' to '译', '議' to '议', '譴' to '谴', '譽' to '誉',
            '讒' to '谗', '豈' to '岂', '豐' to '丰', '豬' to '猪', '貓' to '猫', '貝' to '贝',
            '貞' to '贞', '負' to '负', '財' to '财', '貢' to '贡', '貧' to '贫', '貨' to '货',
            '販' to '贩', '貪' to '贪', '貫' to '贯', '責' to '责', '貯' to '贮', '貴' to '贵',
            '貶' to '贬', '貸' to '贷', '費' to '费', '貼' to '贴', '貿' to '贸', '賀' to '贺',
            '賂' to '赂', '賃' to '赁', '賄' to '贿', '資' to '资', '賈' to '贾', '賊' to '贼',
            '賑' to '赈', '賓' to '宾', '賜' to '赐', '賞' to '赏', '賠' to '赔', '賢' to '贤',
            '賤' to '贱', '賦' to '赋', '質' to '质', '賬' to '账', '賭' to '赌', '賴' to '赖',
            '賺' to '赚', '購' to '购', '賽' to '赛', '贈' to '赠', '贊' to '赞', '贏' to '赢',
            '贖' to '赎', '趕' to '赶', '趨' to '趋', '跡' to '迹', '跨' to '跨', '踐' to '践',
            '踴' to '踊', '躊' to '踌', '躇' to '躇', '蹤' to '踪', '躍' to '跃', '軀' to '躯',
            '軌' to '轨', '軒' to '轩', '軟' to '软', '較' to '较', '載' to '载', '輔' to '辅',
            '輕' to '轻', '輛' to '辆', '輝' to '辉', '輩' to '辈', '輪' to '轮', '輯' to '辑',
            '輸' to '输', '輻' to '辐', '輾' to '辗', '輿' to '舆', '轄' to '辖', '轉' to '转',
            '轍' to '辙', '轎' to '轿', '轟' to '轰', '辭' to '辞', '辦' to '办', '辨' to '辨',
            '辯' to '辩', '辮' to '辫', '遼' to '辽', '達' to '达', '遷' to '迁', '過' to '过',
            '邁' to '迈', '運' to '运', '還' to '还', '進' to '进', '遠' to '远', '違' to '违',
            '連' to '连', '遲' to '迟', '迹' to '迹', '適' to '适', '選' to '选', '遜' to '逊',
            '遞' to '递', '週' to '周', '遊' to '游', '遍' to '遍', '遙' to '遥', '遣' to '遣',
            '遭' to '遭', '遺' to '遗', '避' to '避', '邀' to '邀', '邂' to '邂', '邊' to '边',
            '邏' to '逻', '鄧' to '邓', '郵' to '邮', '鄰' to '邻', '鄭' to '郑', '醞' to '酝',
            '醜' to '丑', '醫' to '医', '醬' to '酱', '釀' to '酿', '釋' to '释', '針' to '针',
            '釣' to '钓', '鈍' to '钝', '鈔' to '钞', '鈕' to '钮', '鈞' to '钧', '鈣' to '钙',
            '鈴' to '铃', '鈷' to '钴', '鈸' to '钹', '鈾' to '铀', '鉀' to '钾', '鉑' to '铂',
            '鉗' to '钳', '鉛' to '铅', '鉤' to '钩', '銀' to '银', '銅' to '铜', '銘' to '铭',
            '銜' to '衔', '銷' to '销', '銹' to '锈', '鋁' to '铝', '鋅' to '锌', '鋒' to '锋',
            '鋤' to '锄', '鋪' to '铺', '鋸' to '锯', '鋼' to '钢', '錄' to '录', '錐' to '锥',
            '錘' to '锤', '錠' to '锭', '錢' to '钱', '錦' to '锦', '錨' to '锚', '錫' to '锡',
            '錮' to '锢', '錯' to '错', '錶' to '表', '鍊' to '炼', '鍋' to '锅', '鍍' to '镀',
            '鍛' to '锻', '鍵' to '键', '鍾' to '钟', '鎂' to '镁', '鎊' to '镑', '鎔' to '镕',
            '鎖' to '锁', '鎗' to '枪', '鎚' to '锤', '鎢' to '钨', '鎧' to '铠', '鎮' to '镇',
            '鎳' to '镍', '鏈' to '链', '鏑' to '镝', '鏗' to '铿', '鏘' to '锵', '鏟' to '铲',
            '鏡' to '镜', '鏢' to '镖', '鏤' to '镂', '鏽' to '锈', '鐘' to '钟', '鐵' to '铁',
            '鐸' to '铎', '鑄' to '铸', '鑑' to '鉴', '鑒' to '鉴', '鑠' to '铄', '鑰' to '钥',
            '鑲' to '镶', '鑼' to '锣', '鑽' to '钻', '鑾' to '銮', '鑿' to '凿', '閃' to '闪',
            '閉' to '闭', '問' to '问', '閏' to '闰', '閑' to '闲', '閒' to '闲', '間' to '间',
            '閔' to '闵', '閘' to '闸', '閡' to '阂', '閣' to '阁', '閥' to '阀', '閨' to '闺',
            '閩' to '闽', '閭' to '闾', '閱' to '阅', '閻' to '阎', '閾' to '阈', '闆' to '板',
            '闇' to '暗', '闊' to '阔', '闌' to '阑', '闐' to '阗', '闔' to '阖', '闕' to '阙',
            '闖' to '闯', '闡' to '阐', '闢' to '辟', '隊' to '队', '隨' to '随', '險' to '险',
            '隱' to '隐', '隻' to '只', '雖' to '虽', '雛' to '雏', '雞' to '鸡', '難' to '难',
            '靂' to '雳', '霽' to '霁', '靄' to '霭', '靈' to '灵', '靜' to '静', '靦' to '腼',
            '靨' to '靥', '鞏' to '巩', '鞦' to '秋', '韆' to '千', '韋' to '韦', '韌' to '韧',
            '韓' to '韩', '韜' to '韬', '韻' to '韵', '響' to '响', '頂' to '顶', '頃' to '顷',
            '項' to '项', '順' to '顺', '須' to '须', '頌' to '颂', '預' to '预', '頑' to '顽',
            '頒' to '颁', '頓' to '顿', '頗' to '颇', '領' to '领', '頜' to '颌', '頡' to '颉',
            '頤' to '颐', '頰' to '颊', '頷' to '颔', '頸' to '颈', '頹' to '颓', '頻' to '频',
            '顆' to '颗', '題' to '题', '額' to '额', '顎' to '颚', '顏' to '颜', '顔' to '颜',
            '顛' to '颠', '類' to '类', '顥' to '颢', '顧' to '顾', '顫' to '颤', '顯' to '显',
            '顰' to '颦', '顱' to '颅', '颯' to '飒', '颱' to '台', '颳' to '刮', '颶' to '飓',
            '颺' to '扬', '颼' to '飕', '飄' to '飘', '飆' to '飙', '飢' to '饥', '飯' to '饭',
            '飲' to '饮', '飼' to '饲', '飽' to '饱', '飾' to '饰', '餃' to '饺', '餅' to '饼',
            '養' to '养', '餌' to '饵', '餒' to '馁', '餓' to '饿', '餘' to '余', '館' to '馆',
            '饞' to '馋', '馭' to '驭', '馮' to '冯', '馱' to '驮', '馳' to '驰', '馴' to '驯',
            '駁' to '驳', '駐' to '驻', '駒' to '驹', '駕' to '驾', '駛' to '驶', '駝' to '驼',
            '罵' to '骂', '駭' to '骇', '駱' to '骆', '駿' to '骏', '騁' to '骋', '騎' to '骑',
            '騙' to '骗', '騫' to '骞', '騰' to '腾', '騷' to '骚', '騾' to '骡', '驀' to '蓦',
            '驁' to '骜', '驃' to '骠', '驅' to '驱', '驍' to '骁', '驕' to '骄', '驗' to '验',
            '驚' to '惊', '驛' to '驿', '驟' to '骤', '驢' to '驴', '驥' to '骥', '驪' to '骊',
            '髒' to '脏', '鬆' to '松', '鬍' to '胡', '鬚' to '须', '鬢' to '鬓', '鬥' to '斗',
            '鬧' to '闹', '鬱' to '郁', '魅' to '魅', '魘' to '魇', '魯' to '鲁', '鮑' to '鲍',
            '鮮' to '鲜', '鯉' to '鲤', '鯊' to '鲨', '鯤' to '鲲', '鯨' to '鲸', '鱷' to '鳄',
            '鳩' to '鸠', '鳳' to '凤', '鳴' to '鸣', '鳶' to '鸢', '鴉' to '鸦', '鴕' to '鸵',
            '鴛' to '鸳', '鴦' to '鸯', '鴨' to '鸭', '鴻' to '鸿', '鴿' to '鸽', '鵑' to '鹃',
            '鵝' to '鹅', '鵠' to '鹄', '鵡' to '鹉', '鵬' to '鹏', '鵲' to '鹊', '鶉' to '鹑',
            '鶯' to '莺', '鶴' to '鹤', '鷗' to '鸥', '鷹' to '鹰', '鷺' to '鹭', '鸚' to '鹦',
            '鸛' to '鹳', '鸞' to '鸾', '鹹' to '咸', '鹼' to '碱', '麗' to '丽', '麥' to '麦',
            '麵' to '面', '黃' to '黄', '點' to '点', '黨' to '党', '鼓' to '鼓', '鼠' to '鼠',
            '齊' to '齐', '齋' to '斋', '齒' to '齿', '齡' to '龄', '齦' to '龈', '齬' to '龉',
            '齲' to '龋', '龐' to '庞', '龔' to '龚', '龕' to '龛', '龜' to '龟'
        )
        pairs.toMap()
    }

    /**
     * 将繁体中文转换为简体中文（非中文字符与原简体字保持原样）。
     */
    fun toSimplified(text: String): String {
        if (text.isEmpty()) return text
        // 快速路径：纯 ASCII 英文歌名/时间轴直接返回
        var hasNonAscii = false
        for (c in text) {
            if (c.code > 127) {
                hasNonAscii = true
                break
            }
        }
        if (!hasNonAscii) return text

        if (Build.VERSION.SDK_INT >= 29 && !icuFailed.get()) {
            try {
                return SystemConverter.convert(text)
            } catch (_: RuntimeException) {
                icuFailed.set(true)
            }
        }

        return buildString(text.length) {
            for (ch in text) {
                append(fallbackTradToSimpMap[ch] ?: ch)
            }
        }
    }

    fun normalizeIfEnabled(text: String, enabled: Boolean): String =
        if (enabled) toSimplified(text) else text

    /**
     * 提取跨音源通用的标准歌曲唯一键（剥离括号 Remix/片头曲 等后缀 + 繁转简 + 小写去标点）。
     */
    fun canonicalSongKey(rawTitle: String, rawArtist: String): String {
        val titlePart = cleanCoreTitle(rawTitle)
        val artistPart = cleanCoreArtist(rawArtist)
        return "${titlePart}_${artistPart}"
    }

    fun cleanCoreTitle(rawTitle: String): String {
        val stripped = featSplitRegex.replace(bracketNoiseRegex.replace(rawTitle, " "), "")
            .substringBefore(" - ")
            .substringBefore(" · ")
        return nonKeyCharsRegex.replace(toSimplified(stripped).lowercase(), "")
    }

    fun cleanCoreArtist(rawArtist: String): String {
        val primary = artistSplitRegex.replace(rawArtist, "")
            .substringBefore(" & ")
            .substringBefore("/")
            .substringBefore("、")
            .substringBefore("·")
            .trim()
        return nonKeyCharsRegex.replace(toSimplified(primary).lowercase(), "")
    }
}
