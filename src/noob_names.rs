use rand::seq::SliceRandom;
use rand::thread_rng;

/// Random noob/nickname names for players who haven't set a nickname
pub const NOOB_NAMES: &[&str] = &[
    // 菜菜系列
    "菜菜",
    "小菜鸡",
    "菜狗",
    "菜狗子",
    "萌新",
    "新手",
    "入门",
    "初学者",
    "小白",
    "小白玩家",
    // 可爱系列
    "小可爱",
    "萌萌",
    "小萌新",
    "小呆呆",
    "憨憨",
    "小糊涂",
    // 动物系列
    "小菜喵",
    "小菜兔",
    "小菜熊",
    "菜鸡",
    "小菜鸡",
    // 其他有趣的名字
    "围棋新人",
    "五子棋新手",
    "学习中",
    "正在练习",
    "还需努力",
    "多多指教",
    "请多关照",
    "新手玩家",
    "刚入门",
    "学习中",
];

/// Get a random noob name
pub fn get_random_noob_name() -> &'static str {
    let mut rng = thread_rng();
    NOOB_NAMES.choose(&mut rng).copied().unwrap_or("萌新")
}

/// Check if a name looks like a noob name (for migration purposes)
pub fn is_noob_name(name: &str) -> bool {
    NOOB_NAMES.contains(&name)
}
