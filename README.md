# eSIM管家 🦙

给不支持 eSIM 的安卓手机用的小白卡（可移除 eUICC）管家 App：号码台账、保号倒计时、扫码写卡、ClubSIM 指南。

## 为什么写卡要跳 EasyEUICC

小白卡的 ARA-M 白名单里预置的是官方 [EasyEUICC](https://easyeuicc.org) 的签名哈希。签名对不上的 App，卡插在手机里会拒绝访问。所以本 App 负责好看的界面、台账和提醒，真正下载 eSIM 配置文件那一步通过 `lpa:` 深链交给官方 EasyEUICC 完成。USB 读卡器模式不受 ARA-M 限制。

## 功能

- **台账**：号码条目增删改、保号到期倒计时（30 天内橙色提醒、过期红色）
- **写卡**：扫码（ML Kit）或粘贴 LPA 激活码，解析 SM-DP+ 地址与 Matching ID，一键跳 EasyEUICC
- **指南**：ClubSIM 开卡凑单、实名、每年 15 港币保号、炸卡重发二维码流程

## 构建

GitHub Actions 自动编译：push 到 main 产出 artifact，打 `v*` tag 发布 Release APK。

本地构建需要 JDK 17 与 Gradle 8.9+：

```bash
gradle :app:assembleDebug
```

## 说明

- 包名 `ai.muse.esimmanager`，minSdk 26
- 数据只存本机 SharedPreferences，不联网、不上传
- 与 ClubSIM、EasyEUICC 官方无关
