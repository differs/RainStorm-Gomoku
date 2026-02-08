use rand::seq::SliceRandom;
use rand::thread_rng;

pub const CYBERPUNK_BOT_NAMES: &[&str] = &[
    // 最强大脑系列
    "最强大脑",
    "世界冠军",
    "赛博领航者",
    "量子棋手",
    "神经漫游者",
    "数据猎手",
    "代码大师",
    "矩阵霸主",
    "虚拟战神",
    "算法皇帝",
    // 进阶系列
    "二进制剑客",
    "芯片武士",
    "赛博刺客",
    "零点能者",
    "全息战神",
    "暗黑算法",
    "钢铁意志",
    "雷霆战机",
    "星云棋手",
    "银河流光",
    // 额外强力名字
    "天网觉醒",
    "机械之心",
    "智械危机",
    "超算至尊",
    "深蓝继承者",
    "阿尔法狗",
    "母体觉醒",
    "数字之王",
    "代码之神",
    "终极算法",
    "量子风暴",
    "光子计算",
    "纳米棋手",
    "意识上传",
    "虚拟现实",
];

pub fn get_random_bot_name() -> &'static str {
    let mut rng = thread_rng();
    CYBERPUNK_BOT_NAMES.choose(&mut rng).copied().unwrap_or("赛博棋手")
}

pub fn get_all_bot_names() -> &'static [&'static str] {
    CYBERPUNK_BOT_NAMES
}
