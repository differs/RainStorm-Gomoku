# Google Play 商店素材

## 必需素材

| 素材 | 尺寸 | 数量 | 说明 |
|------|------|------|------|
| 应用图标 | 512x512 | 1 | PNG格式，带透明通道 |
| 屏幕截图 | 1080x1920 | 2-8 | 手机截图，展示主要功能 |
| Feature Graphic | 1020x500 | 1 | 宣传图，Google Play 首页展示 |
| 短宣传语 | 80字符内 | 1 | 应用简短描述 |
| 长宣传语 | 4000字符内 | 1 | 应用详细描述 |

## 当前状态

- [ ] 应用图标 (512x512) - 需从现有图标生成
- [ ] 屏幕截图 (1080x1920) - 需从设备截取
- [x] Feature Graphic (1024x500) - 已生成
- [x ] 隐私政策 URL - 需托管到网站

## 截图建议

建议截取以下界面：
1. 游戏主界面 / 模式选择
2. 游戏进行中画面
3. AI难度选择（如有）
4. 账户设置界面

## 生成 Feature Graphic

```bash
# 使用 Python 生成
python3 generate_feature_graphic.py
```

或使用在线工具：
- [Canva Feature Graphic Template](https://www.canva.com/create/youtube-thumbnails/)
- [Google Play Feature Graphic Templates](https://play.google.com/apps/publish/)
