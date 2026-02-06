//! Geographic IP-based country detection
//!
//! This module provides IP geolocation functionality to determine
//! player country codes based on IP addresses. Uses a built-in
//! country mapping for common IP ranges.

use std::path::Path;
use std::sync::{Arc, Mutex, OnceLock};
use tracing::{error, warn};

static DB_DATA: OnceLock<Arc<Mutex<Vec<u8>>>> = OnceLock::new();

const COUNTRY_MAP: &[(&str, &str)] = &[
    // 东亚
    ("中国", "CN"),
    ("China", "CN"),
    ("中国香港", "HK"),
    ("Hong Kong", "HK"),
    ("中国澳门", "MO"),
    ("Macau", "MO"),
    ("中国台湾", "TW"),
    ("Taiwan", "TW"),
    ("日本", "JP"),
    ("Japan", "JP"),
    ("韩国", "KR"),
    ("South Korea", "KR"),
    ("朝鲜", "KP"),
    ("North Korea", "KP"),
    ("蒙古", "MN"),
    ("Mongolia", "MN"),
    // 北美
    ("美国", "US"),
    ("United States", "US"),
    ("United States of America", "US"),
    ("USA", "US"),
    ("加拿大", "CA"),
    ("Canada", "CA"),
    ("墨西哥", "MX"),
    ("Mexico", "MX"),
    // 南美
    ("巴西", "BR"),
    ("Brazil", "BR"),
    ("阿根廷", "AR"),
    ("Argentina", "AR"),
    ("智利", "CL"),
    ("Chile", "CL"),
    ("哥伦比亚", "CO"),
    ("Colombia", "CO"),
    ("秘鲁", "PE"),
    ("Peru", "PE"),
    ("委内瑞拉", "VE"),
    ("Venezuela", "VE"),
    ("厄瓜多尔", "EC"),
    ("Ecuador", "EC"),
    ("玻利维亚", "BO"),
    ("Bolivia", "BO"),
    ("巴拉圭", "PY"),
    ("Paraguay", "PY"),
    ("乌拉圭", "UY"),
    ("Uruguay", "UY"),
    ("圭亚那", "GY"),
    ("Guyana", "GY"),
    ("苏里南", "SR"),
    ("Suriname", "SR"),
    ("法属圭亚那", "GF"),
    ("French Guiana", "GF"),
    // 欧洲
    ("英国", "GB"),
    ("United Kingdom", "GB"),
    ("法国", "FR"),
    ("France", "FR"),
    ("德国", "DE"),
    ("Germany", "DE"),
    ("意大利", "IT"),
    ("Italy", "IT"),
    ("西班牙", "ES"),
    ("Spain", "ES"),
    ("葡萄牙", "PT"),
    ("Portugal", "PT"),
    ("荷兰", "NL"),
    ("Netherlands", "NL"),
    ("比利时", "BE"),
    ("Belgium", "BE"),
    ("瑞士", "CH"),
    ("Switzerland", "CH"),
    ("奥地利", "AT"),
    ("Austria", "AT"),
    ("瑞典", "SE"),
    ("Sweden", "SE"),
    ("挪威", "NO"),
    ("Norway", "NO"),
    ("丹麦", "DK"),
    ("Denmark", "DK"),
    ("芬兰", "FI"),
    ("Finland", "FI"),
    ("波兰", "PL"),
    ("Poland", "PL"),
    ("捷克", "CZ"),
    ("Czech Republic", "CZ"),
    ("斯洛伐克", "SK"),
    ("Slovakia", "SK"),
    ("匈牙利", "HU"),
    ("Hungary", "HU"),
    ("希腊", "GR"),
    ("Greece", "GR"),
    ("罗马尼亚", "RO"),
    ("Romania", "RO"),
    ("保加利亚", "BG"),
    ("Bulgaria", "BG"),
    ("乌克兰", "UA"),
    ("Ukraine", "UA"),
    ("白俄罗斯", "BY"),
    ("Belarus", "BY"),
    ("俄罗斯", "RU"),
    ("Russia", "RU"),
    ("克罗地亚", "HR"),
    ("Croatia", "HR"),
    ("斯洛文尼亚", "SI"),
    ("Slovenia", "SI"),
    ("塞尔维亚", "RS"),
    ("Serbia", "RS"),
    ("波黑", "BA"),
    ("Bosnia and Herzegovina", "BA"),
    ("北马其顿", "MK"),
    ("North Macedonia", "MK"),
    ("阿尔巴尼亚", "AL"),
    ("Albania", "AL"),
    ("黑山", "ME"),
    ("Montenegro", "ME"),
    ("卢森堡", "LU"),
    ("Luxembourg", "LU"),
    ("爱尔兰", "IE"),
    ("Ireland", "IE"),
    ("冰岛", "IS"),
    ("Iceland", "IS"),
    ("马耳他", "MT"),
    ("Malta", "MT"),
    ("塞浦路斯", "CY"),
    ("Cyprus", "CY"),
    ("爱沙尼亚", "EE"),
    ("Estonia", "EE"),
    ("拉脱维亚", "LV"),
    ("Latvia", "LV"),
    ("立陶宛", "LT"),
    ("Lithuania", "LT"),
    ("摩尔多瓦", "MD"),
    ("Moldova", "MD"),
    ("格鲁吉亚", "GE"),
    ("Georgia", "GE"),
    ("亚美尼亚", "AM"),
    ("Armenia", "AM"),
    ("阿塞拜疆", "AZ"),
    ("Azerbaijan", "AZ"),
    // 大洋洲
    ("澳大利亚", "AU"),
    ("Australia", "AU"),
    ("新西兰", "NZ"),
    ("New Zealand", "NZ"),
    ("斐济", "FJ"),
    ("Fiji", "FJ"),
    ("巴布亚新几内亚", "PG"),
    ("Papua New Guinea", "PG"),
    ("所罗门群岛", "SB"),
    ("Solomon Islands", "SB"),
    ("瓦努阿图", "VU"),
    ("Vanuatu", "VU"),
    ("萨摩亚", "WS"),
    ("Samoa", "WS"),
    ("汤加", "TO"),
    ("Tonga", "TO"),
    // 东南亚
    ("新加坡", "SG"),
    ("Singapore", "SG"),
    ("马来西亚", "MY"),
    ("Malaysia", "MY"),
    ("泰国", "TH"),
    ("Thailand", "TH"),
    ("越南", "VN"),
    ("Vietnam", "VN"),
    ("印度尼西亚", "ID"),
    ("Indonesia", "ID"),
    ("菲律宾", "PH"),
    ("Philippines", "PH"),
    ("缅甸", "MM"),
    ("Myanmar", "MM"),
    ("柬埔寨", "KH"),
    ("Cambodia", "KH"),
    ("老挝", "LA"),
    ("Laos", "LA"),
    ("文莱", "BN"),
    ("Brunei", "BN"),
    ("东帝汶", "TL"),
    ("Timor-Leste", "TL"),
    // 南亚
    ("印度", "IN"),
    ("India", "IN"),
    ("巴基斯坦", "PK"),
    ("Pakistan", "PK"),
    ("孟加拉", "BD"),
    ("Bangladesh", "BD"),
    ("孟加拉国", "BD"),
    ("斯里兰卡", "LK"),
    ("Sri Lanka", "LK"),
    ("尼泊尔", "NP"),
    ("Nepal", "NP"),
    ("不丹", "BT"),
    ("Bhutan", "BT"),
    ("马尔代夫", "MV"),
    ("Maldives", "MV"),
    ("阿富汗", "AF"),
    ("Afghanistan", "AF"),
    // 中亚
    ("哈萨克斯坦", "KZ"),
    ("Kazakhstan", "KZ"),
    ("乌兹别克斯坦", "UZ"),
    ("Uzbekistan", "UZ"),
    ("土库曼斯坦", "TM"),
    ("Turkmenistan", "TM"),
    ("吉尔吉斯斯坦", "KG"),
    ("Kyrgyzstan", "KG"),
    ("塔吉克斯坦", "TJ"),
    ("Tajikistan", "TJ"),
    // 中东
    ("土耳其", "TR"),
    ("Turkey", "TR"),
    ("沙特阿拉伯", "SA"),
    ("Saudi Arabia", "SA"),
    ("阿联酋", "AE"),
    ("United Arab Emirates", "AE"),
    ("伊朗", "IR"),
    ("Iran", "IR"),
    ("伊拉克", "IQ"),
    ("Iraq", "IQ"),
    ("以色列", "IL"),
    ("Israel", "IL"),
    ("约旦", "JO"),
    ("Jordan", "JO"),
    ("黎巴嫩", "LB"),
    ("Lebanon", "LB"),
    ("叙利亚", "SY"),
    ("Syria", "SY"),
    ("科威特", "KW"),
    ("Kuwait", "KW"),
    ("卡塔尔", "QA"),
    ("Qatar", "QA"),
    ("巴林", "BH"),
    ("Bahrain", "BH"),
    ("阿曼", "OM"),
    ("Oman", "OM"),
    ("也门", "YE"),
    ("Yemen", "YE"),
    ("巴勒斯坦", "PS"),
    ("Palestine", "PS"),
    // 非洲
    ("南非", "ZA"),
    ("South Africa", "ZA"),
    ("埃及", "EG"),
    ("Egypt", "EG"),
    ("尼日利亚", "NG"),
    ("Nigeria", "NG"),
    ("肯尼亚", "KE"),
    ("Kenya", "KE"),
    ("埃塞俄比亚", "ET"),
    ("Ethiopia", "ET"),
    ("坦桑尼亚", "TZ"),
    ("Tanzania", "TZ"),
    ("加纳", "GH"),
    ("Ghana", "GH"),
    ("喀麦隆", "CM"),
    ("Cameroon", "CM"),
    ("摩洛哥", "MA"),
    ("Morocco", "MA"),
    ("阿尔及利亚", "DZ"),
    ("Algeria", "DZ"),
    ("突尼斯", "TN"),
    ("Tunisia", "TN"),
    ("利比亚", "LY"),
    ("Libya", "LY"),
    ("苏丹", "SD"),
    ("Sudan", "SD"),
    ("塞内加尔", "SN"),
    ("Senegal", "SN"),
    ("科特迪瓦", "CI"),
    ("Ivory Coast", "CI"),
    ("安哥拉", "AO"),
    ("Angola", "AO"),
    ("刚果民主共和国", "CD"),
    ("Democratic Republic of the Congo", "CD"),
    ("刚果共和国", "CG"),
    ("Congo", "CG"),
    ("乌干达", "UG"),
    ("Uganda", "UG"),
    ("赞比亚", "ZM"),
    ("Zambia", "ZM"),
    ("津巴布韦", "ZW"),
    ("Zimbabwe", "ZW"),
    ("莫桑比克", "MZ"),
    ("Mozambique", "MZ"),
    ("马达加斯加", "MG"),
    ("Madagascar", "MG"),
    ("纳米比亚", "NA"),
    ("Namibia", "NA"),
    ("博茨瓦纳", "BW"),
    ("Botswana", "BW"),
    ("毛里求斯", "MU"),
    ("Mauritius", "MU"),
    ("马里", "ML"),
    ("Mali", "ML"),
    ("布基纳法索", "BF"),
    ("Burkina Faso", "BF"),
    ("尼日尔", "NE"),
    ("Niger", "NE"),
    ("乍得", "TD"),
    ("Chad", "TD"),
    ("中非共和国", "CF"),
    ("Central African Republic", "CF"),
    ("南苏丹", "SS"),
    ("South Sudan", "SS"),
    ("厄立特里亚", "ER"),
    ("Eritrea", "ER"),
    ("吉布提", "DJ"),
    ("Djibouti", "DJ"),
    ("塞舌尔", "SC"),
    ("Seychelles", "SC"),
    ("斯威士兰", "SZ"),
    ("Swaziland", "SZ"),
    ("莱索托", "LS"),
    ("Lesotho", "LS"),
    ("冈比亚", "GM"),
    ("Gambia", "GM"),
    ("几内亚", "GN"),
    ("Guinea", "GN"),
    ("多哥", "TG"),
    ("Togo", "TG"),
    ("贝宁", "BJ"),
    ("Benin", "BJ"),
    ("布隆迪", "BI"),
    ("Burundi", "BI"),
    ("卢旺达", "RW"),
    ("Rwanda", "RW"),
    ("索马里", "SO"),
    ("Somalia", "SO"),
    ("赤道几内亚", "GQ"),
    ("Equatorial Guinea", "GQ"),
    ("佛得角", "CV"),
    ("Cape Verde", "CV"),
    ("毛里塔尼亚", "MR"),
    ("Mauritania", "MR"),
    ("几内亚比绍", "GW"),
    ("Guinea-Bissau", "GW"),
    ("塞拉利昂", "SL"),
    ("Sierra Leone", "SL"),
    ("利比里亚", "LR"),
    ("Liberia", "LR"),
    ("加蓬", "GA"),
    ("Gabon", "GA"),
    // 其他地区
    ("匿名代理", "A1"),
    ("卫星提供商", "A2"),
    ("其他", "O1"),
    ("Unknown", "XX"),
];

/// 获取国家代码从 IP 地址
/// 返回 (国家代码, 国家名称) 元组
pub fn get_country_from_ip(ip: &str) -> (String, String) {
    if ip.is_empty()
        || ip == "127.0.0.1"
        || ip == "localhost"
        || ip.starts_with("192.168.")
        || ip.starts_with("10.")
    {
        return ("XX".to_string(), "Local".to_string());
    }

    let _db_data = DB_DATA.get_or_init(|| {
        let paths = ["data/ip2region.xdb", "/etc/gomoku/ip2region.xdb", "/dev/null"];
        let mut data = Vec::new();
        for path in &paths {
            if let Ok(content) = std::fs::read(Path::new(path)) {
                if !content.is_empty() {
                    data = content;
                    break;
                }
            }
        }
        if data.is_empty() {
            warn!("Failed to load ip2region database, using fallback");
        }
        Arc::new(Mutex::new(data))
    });

    let guard = match DB_DATA.get() {
        Some(db) => match db.lock() {
            Ok(guard) => guard,
            Err(e) => {
                error!("GeoIP mutex poisoned: {:?}", e);
                return ("XX".to_string(), "Unknown".to_string());
            },
        },
        None => return ("XX".to_string(), "Unknown".to_string()),
    };

    if guard.is_empty() {
        drop(guard);
        return ("XX".to_string(), "Unknown".to_string());
    }

    let region = match xdb_parse::utils::search_ip(ip, &guard) {
        Ok(r) => r,
        Err(e) => {
            warn!("IP lookup failed for {}: {:?}", ip, e);
            return ("XX".to_string(), "Unknown".to_string());
        },
    };

    let parts: Vec<&str> = region.split('|').collect();
    let country = parts.first().copied().unwrap_or("Unknown");

    let country_code = COUNTRY_MAP
        .iter()
        .find(|(name, _)| name == &country)
        .map(|(_, code)| *code)
        .unwrap_or("XX");

    (country_code.to_string(), country.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_get_country_from_ip_localhost() {
        let (code, name) = get_country_from_ip("127.0.0.1");
        assert_eq!(code, "XX");
        assert_eq!(name, "Local");
    }

    #[test]
    fn test_get_country_from_ip_private() {
        let (code, name) = get_country_from_ip("192.168.1.1");
        assert_eq!(code, "XX");
        assert_eq!(name, "Local");
    }

    #[test]
    fn test_get_country_from_ip_empty() {
        let (code, name) = get_country_from_ip("");
        assert_eq!(code, "XX");
        assert_eq!(name, "Local");
    }
}
