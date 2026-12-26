# ChangeLog

## Version [v3.4.7](https://github.com/ModularMCLib/DataEnergistics/compare/v3.4.6-1.21...v3.4.7-1.21)
### Fixed

- 修复三位一体合成提前耗尽循环启动材料导致的卡单 by @QiuYe-QAQ in [#501](https://github.com/ModularMCLib/DataEnergistics/pull/501)

### Changed

- 重构合成计划图，接入 CalculatorCirrus 原生排线与物料关系表 by @QiuYe-QAQ in [#500](https://github.com/ModularMCLib/DataEnergistics/pull/500)

 
## Version [v3.4.6](https://github.com/ModularMCLib/DataEnergistics/compare/v3.4.5-1.21...v3.4.6-1.21)
### Added

- 新增自定义附魔与数位化铁砧等级突破 by @fish1145 in [#485](https://github.com/ModularMCLib/DataEnergistics/pull/485)
- 支持合成工具消耗耐电转换电量 by @QiuYe-QAQ in [#489](https://github.com/ModularMCLib/DataEnergistics/pull/489)
- 修复订单包裹下单完成后不弹提示，并按目标资源显示名称 by @QiuYe-QAQ in [#494](https://github.com/ModularMCLib/DataEnergistics/pull/494)
- 修复玩家终端配方转移并支持机器按面接收多种配料 by @QiuYe-QAQ in [#491](https://github.com/ModularMCLib/DataEnergistics/pull/491)
- 新增 ME 时间发信器与纯 LDLib2 双时钟界面 by @QiuYe-QAQ in [#493](https://github.com/ModularMCLib/DataEnergistics/pull/493)
- 扩展扩容附魔的储能、存储与耐久兼容 by @fish1145 in [#495](https://github.com/ModularMCLib/DataEnergistics/pull/495)
- 将浮游炮替换为模块化无人机并改进飞行与战斗 AI by @QiuYe-QAQ in [#440](https://github.com/ModularMCLib/DataEnergistics/pull/440)
- 优化数据光剑与数据圣裁者的挥击和剑气 by @QiuYe-QAQ in [#464](https://github.com/ModularMCLib/DataEnergistics/pull/464)
- 新增可配置玩偶与曲柄协作 by @fish1145 in [#490](https://github.com/ModularMCLib/DataEnergistics/pull/490)

### Fixed

- 修复数据提取仪规则写坏时客户端崩溃（跳过空白行 + 失败降级） by @Merry0222 in [#488](https://github.com/ModularMCLib/DataEnergistics/pull/488)
- 数据提取仪规则整表为空白占位行时回退到内置默认规则 by @Merry0222 in [#492](https://github.com/ModularMCLib/DataEnergistics/pull/492)
- 修复订单包裹下单完成后不弹提示，并按目标资源显示名称 by @QiuYe-QAQ in [#494](https://github.com/ModularMCLib/DataEnergistics/pull/494)
- 修复玩家终端配方转移并支持机器按面接收多种配料 by @QiuYe-QAQ in [#491](https://github.com/ModularMCLib/DataEnergistics/pull/491)
- 将浮游炮替换为模块化无人机并改进飞行与战斗 AI by @QiuYe-QAQ in [#440](https://github.com/ModularMCLib/DataEnergistics/pull/440)

### Changed

- 优化三位一体首次规划、跨产物缓存复用与异步确认，简化供应器身份 API by @QiuYe-QAQ in [#496](https://github.com/ModularMCLib/DataEnergistics/pull/496)
- 升级 LDLib2 至 2.2.52，统一 UI 模板、样式和控件绑定 by @QiuYe-QAQ in [#497](https://github.com/ModularMCLib/DataEnergistics/pull/497)

 
## Version [v3.4.5](https://github.com/ModularMCLib/DataEnergistics/compare/v3.4.4-1.21...v3.4.5-1.21)
### Added

- 接入 Thaumaturge 封包合成与数位化供应接口 by @QiuYe-QAQ in [#476](https://github.com/ModularMCLib/DataEnergistics/pull/476)
- 修复自适应和极限承载接口的远程批量抽取 by @QiuYe-QAQ in [#477](https://github.com/ModularMCLib/DataEnergistics/pull/477)
- 接入 Spectrum 和 Theurgy，调整 Thaumaturge 的封包供料 by @QiuYe-QAQ in [#478](https://github.com/ModularMCLib/DataEnergistics/pull/478)

### Fixed

- 修复早期 Mixin 日志导致的 KubeJS 启动崩溃 by @QiuYe-QAQ in [#459](https://github.com/ModularMCLib/DataEnergistics/pull/459)
- 补全 NeoForge 和 CurseForge 依赖元数据 by @QiuYe-QAQ in [#461](https://github.com/ModularMCLib/DataEnergistics/pull/461)
- 修复数据提取器规则 YAML 的空 ID 读写并调整 Create 编译依赖 by @QiuYe-QAQ in [#462](https://github.com/ModularMCLib/DataEnergistics/pull/462)
- 修复 Registrate 仓库并更新 1.21.1 模组依赖 by @QiuYe-QAQ in [#463](https://github.com/ModularMCLib/DataEnergistics/pull/463)
- 修复 Malum 与 Lodestone 的启动兼容性 by @QiuYe-QAQ in [#465](https://github.com/ModularMCLib/DataEnergistics/pull/465)
- 优化三位一体循环缺料诊断 by @QiuYe-QAQ in [#466](https://github.com/ModularMCLib/DataEnergistics/pull/466)
- 修复合成图导出的物品光效渲染 by @QiuYe-QAQ in [#467](https://github.com/ModularMCLib/DataEnergistics/pull/467)
- 修复三位一体循环求解与压缩器催化剂，补全 GuideME by @QiuYe-QAQ in [#468](https://github.com/ModularMCLib/DataEnergistics/pull/468)
- 修复 ExtendedAE Plus 上传搜索词被提前清空 by @QiuYe-QAQ in [#469](https://github.com/ModularMCLib/DataEnergistics/pull/469)
- 修复三位一体规划、封包返还和确认页排序 by @QiuYe-QAQ in [#471](https://github.com/ModularMCLib/DataEnergistics/pull/471)
- 修复 Occultism 嵌套仪式和自适应封包发配 by @QiuYe-QAQ in [#473](https://github.com/ModularMCLib/DataEnergistics/pull/473)
- 修复星辉祭坛的封包批量发配 by @QiuYe-QAQ in [#474](https://github.com/ModularMCLib/DataEnergistics/pull/474)
- 修复灵灾符文工作台封包下单断线 by @QiuYe-QAQ in [#475](https://github.com/ModularMCLib/DataEnergistics/pull/475)
- 恢复下单数量输入框的默认全选 by @QiuYe-QAQ in [#482](https://github.com/ModularMCLib/DataEnergistics/pull/482)
- 修复极限承载接口直接取出非物品资源 by @QiuYe-QAQ in [#483](https://github.com/ModularMCLib/DataEnergistics/pull/483)

### Changed

- 接入 Goety 亡灵火炬和女巫坩埚封包自动化 by @QiuYe-QAQ in [#479](https://github.com/ModularMCLib/DataEnergistics/pull/479)

 
## Version [v3.4.4](https://github.com/ModularMCLib/DataEnergistics/compare/v3.4.3-1.21...v3.4.4-1.21)
### Added

- 修复启动初始化顺序并整理事件注册 by @QiuYe-QAQ in [#457](https://github.com/ModularMCLib/DataEnergistics/pull/457)

### Fixed

- 修正 mc-publish 的 CurseForge 依赖映射 by @QiuYe-QAQ in [#454](https://github.com/ModularMCLib/DataEnergistics/pull/454)
- 修复生产环境早期 Mixin 类加载 by @QiuYe-QAQ in [#456](https://github.com/ModularMCLib/DataEnergistics/pull/456)

### Changed

- 修复启动初始化顺序并整理事件注册 by @QiuYe-QAQ in [#457](https://github.com/ModularMCLib/DataEnergistics/pull/457)

 
## Version [v3.4.3](https://github.com/ModularMCLib/DataEnergistics/compare/v3.4.2-1.21...v3.4.3-1.21)
### Changed

- 将AECS具体集成迁出DE仓库 by @QiuYe-QAQ in [#451](https://github.com/ModularMCLib/DataEnergistics/pull/451)

 
## Version [v3.4.2](https://github.com/ModularMCLib/DataEnergistics/compare/v3.4.1-1.21...v3.4.2-1.21)
### Added

- 补充数位三叉戟锻造配方 by @QiuYe-QAQ in [#443](https://github.com/ModularMCLib/DataEnergistics/pull/443)
- 公开原生供应器与增殖产物的可选接入API by @QiuYe-QAQ in [#450](https://github.com/ModularMCLib/DataEnergistics/pull/450)

### Fixed

- 升级前置依赖并迁移 GuideME 原生深层目录 by @QiuYe-QAQ in [#442](https://github.com/ModularMCLib/DataEnergistics/pull/442)
- 修复多方块核心与框架的遮挡和面剔除 by @QiuYe-QAQ in [#444](https://github.com/ModularMCLib/DataEnergistics/pull/444)
- 修复非法样板导致全网合成失败并接入 EMC 批量发配 by @QiuYe-QAQ in [#446](https://github.com/ModularMCLib/DataEnergistics/pull/446)
- 统一数据提取器待产出存储 by @QiuYe-QAQ in [#447](https://github.com/ModularMCLib/DataEnergistics/pull/447)
- 修复第三方供应器身份并将红石派发与界面扩展迁为注册 by @QiuYe-QAQ in [#449](https://github.com/ModularMCLib/DataEnergistics/pull/449)

### Changed

- 升级前置依赖并迁移 GuideME 原生深层目录 by @QiuYe-QAQ in [#442](https://github.com/ModularMCLib/DataEnergistics/pull/442)
- 优化三位一体规划捕获、进度同步与诊断数据 by @QiuYe-QAQ in [#448](https://github.com/ModularMCLib/DataEnergistics/pull/448)
- 修复第三方供应器身份并将红石派发与界面扩展迁为注册 by @QiuYe-QAQ in [#449](https://github.com/ModularMCLib/DataEnergistics/pull/449)

 
## Version [v3.4.1](https://github.com/ModularMCLib/DataEnergistics/compare/v3.4.0-1.21...v3.4.1-1.21)
### Added

- 调整浮游炮数值并拆分平台视觉能力 by @QiuYe-123 in [#429](https://github.com/ModularMCLib/DataEnergistics/pull/429)
- 完善武器平台研究、生命防护与配置交互 by @QiuYe-123 in [#434](https://github.com/ModularMCLib/DataEnergistics/pull/434)

### Fixed

- 调整浮游炮数值并拆分平台视觉能力 by @QiuYe-123 in [#429](https://github.com/ModularMCLib/DataEnergistics/pull/429)
- 修复自适应样板供应器连接设置的缺省值 by @QiuYe-123 in [#433](https://github.com/ModularMCLib/DataEnergistics/pull/433)
- 修复在线面板拆除时的重复自毁 by @QiuYe-123 in [#436](https://github.com/ModularMCLib/DataEnergistics/pull/436)

### Changed

- 重构 Mixin 加载条件并统一配置管理 by @QiuYe-123 in [#430](https://github.com/ModularMCLib/DataEnergistics/pull/430)
- 接入 Mixin 库并整理加载条件与服务端功能配置 by @QiuYe-123 in [#432](https://github.com/ModularMCLib/DataEnergistics/pull/432)
- 重组战术 HUD 双侧武器布局与顶部导航信息 by @QiuYe-123 in [#435](https://github.com/ModularMCLib/DataEnergistics/pull/435)
- 整理 Mixin 分包并接入开发环境功能 by @QiuYe-123 in [#437](https://github.com/ModularMCLib/DataEnergistics/pull/437)
- 整理主配置分类并支持玩家终端默认开启行为 by @QiuYe-123 in [#439](https://github.com/ModularMCLib/DataEnergistics/pull/439)

 
## Version [v3.4.0](https://github.com/ModularMCLib/DataEnergistics/compare/v3.3.5-1.21...v3.4.0-1.21)
### Added

- 完善数字化供应接口与通用资源产出集成 by @QiuYe-123 in [#379](https://github.com/ModularMCLib/DataEnergistics/pull/379)
- 集成星辉祭坛封包配方 by @QiuYe-123 in [#380](https://github.com/ModularMCLib/DataEnergistics/pull/380)
- 更新轨道设施、维度解离总站模型与恒星通量贴图 by @fish1145 in [#349](https://github.com/ModularMCLib/DataEnergistics/pull/349)
- 恢复星能注入器封包集成与原生产物回收 by @QiuYe-123 in [#381](https://github.com/ModularMCLib/DataEnergistics/pull/381)
- 统一自然灵气 AEKey 并整理资源纹理与渲染 by @QiuYe-123 in [#382](https://github.com/ModularMCLib/DataEnergistics/pull/382)
- 新增数位化改造研究站与科技研究框架 by @QiuYe-123 in [#384](https://github.com/ModularMCLib/DataEnergistics/pull/384)
- 新增玩家强化研究、外部条件与分支互斥 by @QiuYe-123 in [#387](https://github.com/ModularMCLib/DataEnergistics/pull/387)
- 新增 ME 数位化铁砧及物品升级并统一公共 GUI 纹理 by @QiuYe-123 in [#391](https://github.com/ModularMCLib/DataEnergistics/pull/391)
- 新增玩家小终端并统一样板上传界面 by @QiuYe-123 in [#398](https://github.com/ModularMCLib/DataEnergistics/pull/398)
- 更新饰品栏空槽背景纹理 by @QiuYe-123 in [#399](https://github.com/ModularMCLib/DataEnergistics/pull/399)
- 修复研究树分支布局并统一 Tooltip 翻页按键 by @QiuYe-123 in [#404](https://github.com/ModularMCLib/DataEnergistics/pull/404)
- 整合数据三叉戟与数据圣裁开发 by @QiuYe-123 in [#403](https://github.com/ModularMCLib/DataEnergistics/pull/403)
- 支持三位一体超长下单与存储回流 by @QiuYe-123 in [#410](https://github.com/ModularMCLib/DataEnergistics/pull/410)
- 新增数位化武器平台、浮游炮与战术 HUD by @QiuYe-123 in [#408](https://github.com/ModularMCLib/DataEnergistics/pull/408)
- 修复机器派发、研究界面、按键同步与浮游炮集合 by @QiuYe-123 in [#413](https://github.com/ModularMCLib/DataEnergistics/pull/413)
- 新增武器平台效果过滤与飞行挖掘修正 by @QiuYe-123 in [#415](https://github.com/ModularMCLib/DataEnergistics/pull/415)
- 新增大型与极大型成型破坏面板及立方体工作范围 by @QiuYe-123 in [#423](https://github.com/ModularMCLib/DataEnergistics/pull/423)
- 新增倍增卡与焚烧交互，完善设备配方和指南 by @fish1145 in [#426](https://github.com/ModularMCLib/DataEnergistics/pull/426)

### Fixed

- 修复均分塔原生能量接口选路与部分补能 by @QiuYe-123 in [#383](https://github.com/ModularMCLib/DataEnergistics/pull/383)
- 修复配方机器跨槽位数量匹配 by @QiuYe-123 in [#386](https://github.com/ModularMCLib/DataEnergistics/pull/386)
- 统一精准采集判断并修正充盈母岩掉落 by @QiuYe-123 in [#389](https://github.com/ModularMCLib/DataEnergistics/pull/389)
- 缩小研究站背包标题区并修正拖动区域 by @QiuYe-123 in [#393](https://github.com/ModularMCLib/DataEnergistics/pull/393)
- 修正研究站 AE 线缆连接面 by @QiuYe-123 in [#392](https://github.com/ModularMCLib/DataEnergistics/pull/392)
- 修复上传面板避让区域抖动导致的 JEI 重排卡顿 by @QiuYe-123 in [#394](https://github.com/ModularMCLib/DataEnergistics/pull/394)
- 修复线缆透明渲染及数位化铁砧下落与界面交互 by @QiuYe-123 in [#397](https://github.com/ModularMCLib/DataEnergistics/pull/397)
- 整理内容与集成结构并优化运行逻辑 by @QiuYe-123 in [#400](https://github.com/ModularMCLib/DataEnergistics/pull/400)
- 修复玩家终端库存维持、磁卡与网络供货 by @QiuYe-123 in [#401](https://github.com/ModularMCLib/DataEnergistics/pull/401)
- 修复玩家终端库存维持未补至上限就停止 by @QiuYe-123 in [#402](https://github.com/ModularMCLib/DataEnergistics/pull/402)
- 修复 Avaritia 封包远程合成的假玩家位置 by @QiuYe-123 in [#405](https://github.com/ModularMCLib/DataEnergistics/pull/405)
- 修复数据机器行为并翻新采集与产出规则 by @QiuYe-123 in [#406](https://github.com/ModularMCLib/DataEnergistics/pull/406)
- 改用 MixinExtras 优化 CPU 列表兼容并统一容量显示 by @QiuYe-123 in [#407](https://github.com/ModularMCLib/DataEnergistics/pull/407)
- 改用 MixinExtras 提高数据三叉戟伤害注入兼容性 by @QiuYe-123 in [#411](https://github.com/ModularMCLib/DataEnergistics/pull/411)
- 修复进制冗余粒子资源名称不匹配导致的客户端崩溃 by @QiuYe-123 in [#412](https://github.com/ModularMCLib/DataEnergistics/pull/412)
- 修复自然灵气树仪式样板输入补全 by @QiuYe-123 in [#414](https://github.com/ModularMCLib/DataEnergistics/pull/414)
- 修复三位一体大数展示同步并迁移相关普通集合 by @QiuYe-123 in [#416](https://github.com/ModularMCLib/DataEnergistics/pull/416)
- 修复 ExtendedAE-Plus 新版 API 兼容 by @QiuYe-123 in [#417](https://github.com/ModularMCLib/DataEnergistics/pull/417)
- 修复 Sodium 0.8 渲染兼容并改用官方 Maven by @QiuYe-123 in [#420](https://github.com/ModularMCLib/DataEnergistics/pull/420)
- 修复面板与玩家终端非物品资源标记渲染 by @QiuYe-123 in [#427](https://github.com/ModularMCLib/DataEnergistics/pull/427)

### Changed

- 统一数位化武器发射实体并调整弹药伤害与灼烧逻辑 by @QiuYe-123 in [#376](https://github.com/ModularMCLib/DataEnergistics/pull/376)
- 完成 1.21 兼容清理与共享实现整理 by @QiuYe-123 in [#378](https://github.com/ModularMCLib/DataEnergistics/pull/378)
- 完善数字化供应接口与通用资源产出集成 by @QiuYe-123 in [#379](https://github.com/ModularMCLib/DataEnergistics/pull/379)
- 整理内容与集成结构并优化运行逻辑 by @QiuYe-123 in [#400](https://github.com/ModularMCLib/DataEnergistics/pull/400)
- 修复机器派发、研究界面、按键同步与浮游炮集合 by @QiuYe-123 in [#413](https://github.com/ModularMCLib/DataEnergistics/pull/413)

 
## Version [v3.3.5](https://github.com/ModularMCLib/DataEnergistics/compare/v3.3.4-1.21...v3.3.5-1.21)
### Fixed

- 修复异步工厂外部配方读取并统一 XEI 来源 by @QiuYe-123 in [#373](https://github.com/ModularMCLib/DataEnergistics/pull/373)
- 修复 Trinity 大型 DAG 的可复用工具规划 by @QiuYe-123 in [#375](https://github.com/ModularMCLib/DataEnergistics/pull/375)

 
## Version [v3.3.4](https://github.com/ModularMCLib/DataEnergistics/compare/v3.3.3-1.21...v3.3.4-1.21)
### Fixed

- 修复 AE2WTLib 无线样板编码上传面板与默认偏好 by @QiuYe-123 in [#371](https://github.com/ModularMCLib/DataEnergistics/pull/371)
- 修复封包神秘学仪式嵌套祭坛处理 by @QiuYe-123 in [#370](https://github.com/ModularMCLib/DataEnergistics/pull/370)

### Changed

- 统一自适应链接批量轮询发配 by @QiuYe-123 in [#368](https://github.com/ModularMCLib/DataEnergistics/pull/368)
- 修复自适应供应器升级卡规则与兼容效果 by @QiuYe-123 in [#369](https://github.com/ModularMCLib/DataEnergistics/pull/369)

 
## Version [v3.3.3](https://github.com/ModularMCLib/DataEnergistics/compare/v3.3.2-1.21...v3.3.3-1.21)
### Fixed

- 修复封包神秘学仪式中断后的回收 by @QiuYe-123 in [#366](https://github.com/ModularMCLib/DataEnergistics/pull/366)
- 修复样板供应器向 AE2CS 机器发配 by @QiuYe-123 in [#363](https://github.com/ModularMCLib/DataEnergistics/pull/363)

 
## Version [v3.3.2](https://github.com/ModularMCLib/DataEnergistics/compare/v3.3.1-1.21...v3.3.2-1.21)
### Fixed

- 修复 Trinity CPU 容量显示与 AE2 兼容 by @QiuYe-123 in [#364](https://github.com/ModularMCLib/DataEnergistics/pull/364)

 
## Version [v3.3.1](https://github.com/ModularMCLib/DataEnergistics/compare/v3.3.0-1.21...v3.3.1-1.21)
### Fixed

- 修复上传面板打开、定位与自动避让 by @QiuYe-123 in [#361](https://github.com/ModularMCLib/DataEnergistics/pull/361)

 
## Version [v3.3.0](https://github.com/ModularMCLib/DataEnergistics/compare/v3.2.2-1.21...v3.3.0-1.21)
### Added

- 提高三位一体规划默认上限以适配大型整合包 by @QiuYe-123 in [#296](https://github.com/ModularMCLib/DataEnergistics/pull/296)
- 修复合成确认界面 JEI/EMI 收藏缺失材料 by @QiuYe-123 in [#297](https://github.com/ModularMCLib/DataEnergistics/pull/297)
- 重构陨石集群世界生成 by @QiuYe-123 in [#298](https://github.com/ModularMCLib/DataEnergistics/pull/298)
- 扩展 AE2 合成数量输入与校验 by @QiuYe-123 in [#299](https://github.com/ModularMCLib/DataEnergistics/pull/299)
- 实现轨道武器链路与战术火控，移除新增设备配方 by @QiuYe-123 in [#226](https://github.com/ModularMCLib/DataEnergistics/pull/226)
- 重制数位化三模式武器，加入磁盘供弹、弹药效果与铰接动画 by @QiuYe-123 in [#292](https://github.com/ModularMCLib/DataEnergistics/pull/292)
- 完善远程连接器与极限承载接口虚拟库存 by @QiuYe-123 in [#305](https://github.com/ModularMCLib/DataEnergistics/pull/305)
- 添加 ProjectE 可复用物品兼容 by @QiuYe-123 in [#313](https://github.com/ModularMCLib/DataEnergistics/pull/313)
- 修正远程连接线的传输模式配色 by @QiuYe-123 in [#314](https://github.com/ModularMCLib/DataEnergistics/pull/314)
- 添加支持长整型转移与并行搬运的数据 IO 端口 by @QiuYe-123 in [#315](https://github.com/ModularMCLib/DataEnergistics/pull/315)
- 补充 Trinity 驱动与聚能弩界面纹理 by @fish1145 in [#318](https://github.com/ModularMCLib/DataEnergistics/pull/318)
- 重构数据框架链接纹理资源 by @QiuYe-123 in [#320](https://github.com/ModularMCLib/DataEnergistics/pull/320)
- 统一存储核心与数据均分塔配方调整 by @fish1145 in [#321](https://github.com/ModularMCLib/DataEnergistics/pull/321)
- 重排数位化三态武器界面并统一名称配色 by @QiuYe-123 in [#322](https://github.com/ModularMCLib/DataEnergistics/pull/322)
- 重构均分塔能量注解集成并接入 Industrial Foregoing by @QiuYe-123 in [#326](https://github.com/ModularMCLib/DataEnergistics/pull/326)
- 接入数位化武器专用音效 by @QiuYe-123 in [#327](https://github.com/ModularMCLib/DataEnergistics/pull/327)
- 修复三位一体配方组件材料匹配与校验缓存 by @QiuYe-123 in [#330](https://github.com/ModularMCLib/DataEnergistics/pull/330)
- 扩大 ME 吸尘器吸取范围至 5×5×7 by @QiuYe-123 in [#334](https://github.com/ModularMCLib/DataEnergistics/pull/334)
- 修复三位一体超大数量诊断并拆分日志配置 by @QiuYe-123 in [#335](https://github.com/ModularMCLib/DataEnergistics/pull/335)
- 优化三位一体规划捕获与循环模型并统一时间预算 by @QiuYe-123 in [#337](https://github.com/ModularMCLib/DataEnergistics/pull/337)
- 支持三位一体 CPU BigInteger 派发与精确回传 by @QiuYe-123 in [#343](https://github.com/ModularMCLib/DataEnergistics/pull/343)
- 修复开放问题并集中注册三位一体恢复命令 by @QiuYe-123 in [#347](https://github.com/ModularMCLib/DataEnergistics/pull/347)
- 新增数字化封包供应器与真实机器兼容层 by @QiuYe-123 in [#341](https://github.com/ModularMCLib/DataEnergistics/pull/341)
- 扩展原生机器封包兼容并完善发配与资产恢复 by @QiuYe-123 in [#355](https://github.com/ModularMCLib/DataEnergistics/pull/355)

### Fixed

- 修复 AECS 机器发配容量重复计算 by @QiuYe-123 in [#301](https://github.com/ModularMCLib/DataEnergistics/pull/301)
- 修复 Trinity CPU 超大物品取消时的崩溃与卡顿 by @QiuYe-123 in [#303](https://github.com/ModularMCLib/DataEnergistics/pull/303)
- 修复替换计划时的计时类型转换错误 by @QiuYe-123 in [#307](https://github.com/ModularMCLib/DataEnergistics/pull/307)
- 修复客户端渲染依赖配对与 Xaero 版本限制 by @QiuYe-123 in [#308](https://github.com/ModularMCLib/DataEnergistics/pull/308)
- 修复 Xaero World Map 与 XaeroLib 兼容性 by @QiuYe-123 in [#309](https://github.com/ModularMCLib/DataEnergistics/pull/309)
- 暂时停止在开发运行环境加载 ExtendedAE Plus by @QiuYe-123 in [#310](https://github.com/ModularMCLib/DataEnergistics/pull/310)
- 统一返回库存 AE long 容量与远程能力 by @QiuYe-123 in [#328](https://github.com/ModularMCLib/DataEnergistics/pull/328)
- 固定三位一体样板管理界面滚动滑块尺寸 by @QiuYe-123 in [#329](https://github.com/ModularMCLib/DataEnergistics/pull/329)
- 修复三位一体缩点图前驱与后继编号排序 by @QiuYe-123 in [#332](https://github.com/ModularMCLib/DataEnergistics/pull/332)
- 修复三位一体超大数量诊断并拆分日志配置 by @QiuYe-123 in [#335](https://github.com/ModularMCLib/DataEnergistics/pull/335)
- 修复三位一体数据核心恢复存档时重入区块加载 by @QiuYe-123 in [#338](https://github.com/ModularMCLib/DataEnergistics/pull/338)
- 优化三位一体规划捕获与循环模型并统一时间预算 by @QiuYe-123 in [#337](https://github.com/ModularMCLib/DataEnergistics/pull/337)
- 修复三位一体自动搭建首次冲突判定 by @QiuYe-123 in [#342](https://github.com/ModularMCLib/DataEnergistics/pull/342)
- 修复均分塔点对点链接清理与客户端同步 by @QiuYe-123 in [#345](https://github.com/ModularMCLib/DataEnergistics/pull/345)
- 修复开放问题并集中注册三位一体恢复命令 by @QiuYe-123 in [#347](https://github.com/ModularMCLib/DataEnergistics/pull/347)
- 修复退出世界时区块卸载循环与均分塔扫描 by @QiuYe-123 in [#350](https://github.com/ModularMCLib/DataEnergistics/pull/350)

### Changed

- 整理陨石生成与三位一体迁移实现 by @QiuYe-123 in [#302](https://github.com/ModularMCLib/DataEnergistics/pull/302)
- 升级依赖并迁移弃用 API by @QiuYe-123 in [#306](https://github.com/ModularMCLib/DataEnergistics/pull/306)
- 修复处理槽位忽略标记与双向传播 by @QiuYe-123 in [#312](https://github.com/ModularMCLib/DataEnergistics/pull/312)
- 统一分支相关集合实现为 FastUtil by @QiuYe-123 in [#311](https://github.com/ModularMCLib/DataEnergistics/pull/311)
- 统一 API FastUtil 过渡与工具包 by @QiuYe-123 in [#317](https://github.com/ModularMCLib/DataEnergistics/pull/317)
- 重构均分塔能量注解集成并接入 Industrial Foregoing by @QiuYe-123 in [#326](https://github.com/ModularMCLib/DataEnergistics/pull/326)
- 支持三位一体 BigInteger 合批发配并统一 FastUtil 集合链路 by @QiuYe-123 in [#331](https://github.com/ModularMCLib/DataEnergistics/pull/331)
- 重构三位一体样板核心并修复迁移死锁 by @QiuYe-123 in [#336](https://github.com/ModularMCLib/DataEnergistics/pull/336)
- 按模组类别整理集成与 Mixin 目录 by @QiuYe-123 in [#351](https://github.com/ModularMCLib/DataEnergistics/pull/351)

 
## Version [v3.2.2](https://github.com/fish1145/DataEnergistics/compare/v3.2.1-1.21...v3.2.2-1.21)
### Added

- 自动搭建支持 ME 网络、递归容器和流体取料 by @QiuYe-123 in [#294](https://github.com/fish1145/DataEnergistics/pull/294)

### Fixed

- 修复自动搭建缺料时无法继续搭建 by @QiuYe-123 in [#293](https://github.com/fish1145/DataEnergistics/pull/293)

### Changed

- 自动搭建支持 ME 网络、递归容器和流体取料 by @QiuYe-123 in [#294](https://github.com/fish1145/DataEnergistics/pull/294)

 
## Version [v3.2.1](https://github.com/fish1145/DataEnergistics/compare/v3.2.0-1.21...v3.2.1-1.21)
### Added

- Trinity 可复用输入与跨批次驻留 by @QiuYe-123 in [#279](https://github.com/fish1145/DataEnergistics/pull/279)
- 完善数位核心与订单包裹配方、聚能卡弹药及指南资源 by @fish1145 in [#289](https://github.com/fish1145/DataEnergistics/pull/289)

### Fixed

- 修复在线光束方块扳手拆卸后重新生成 by @QiuYe-123 in [#282](https://github.com/fish1145/DataEnergistics/pull/282)
- 修复异步工厂批量发配与超大合成任务数量溢出 by @QiuYe-123 in [#283](https://github.com/fish1145/DataEnergistics/pull/283)
- 修复样板编码时配方上下文被槽位回调清空 by @QiuYe-123 in [#284](https://github.com/fish1145/DataEnergistics/pull/284)
- 修复样板上传页面的帧率下降与渲染层级冲突 by @QiuYe-123 in [#285](https://github.com/fish1145/DataEnergistics/pull/285)
- 修复通用终端选择面板层级并移除多余纹理 by @QiuYe-123 in [#286](https://github.com/fish1145/DataEnergistics/pull/286)
- 修复 JEI 重载时入口重复初始化导致注册失败 by @QiuYe-123 in [#288](https://github.com/fish1145/DataEnergistics/pull/288)
- 修复三位一体样板管理滚动过快、拖动回跳和轨道越界 by @QiuYe-123 in [#290](https://github.com/fish1145/DataEnergistics/pull/290)

### Changed

- 重构合成图排布、循环边界与连线 by @QiuYe-123 in [#287](https://github.com/fish1145/DataEnergistics/pull/287)

 
## Version [v3.2.0](https://github.com/fish1145/DataEnergistics/compare/v3.1.3-1.21...v3.2.0-1.21)
### Added

- 显示 Trinity 合成确认循环分色与执行统计 by @QiuYe-123 in [#202](https://github.com/fish1145/DataEnergistics/pull/202)
- 调整 Trinity 核心档位与默认并行能力 by @QiuYe-123 in [#222](https://github.com/fish1145/DataEnergistics/pull/222)
- 调整 Trinity 样板核心容量与原生 NBT 界面 by @QiuYe-123 in [#230](https://github.com/fish1145/DataEnergistics/pull/230)
- 实现共振音叉、共振晶簇与 Echo 生产链 by @QiuYe-123 in [#187](https://github.com/fish1145/DataEnergistics/pull/187)
- 新增空三位一体单元并修正容量判定 by @QiuYe-123 in [#233](https://github.com/fish1145/DataEnergistics/pull/233)
- 调整残存数据矿石生成 by @fish1145 in [#237](https://github.com/fish1145/DataEnergistics/pull/237)
- 修正 Trinity 无限容量与无效样板状态 by @QiuYe-123 in [#238](https://github.com/fish1145/DataEnergistics/pull/238)
- 补充数据水晶母岩物品标签 by @fish1145 in [#241](https://github.com/fish1145/DataEnergistics/pull/241)
- 调整维度解离总站配方 by @fish1145 in [#242](https://github.com/fish1145/DataEnergistics/pull/242)
- 将数据资源显示名统一为二进制 by @QiuYe-123 in [#243](https://github.com/fish1145/DataEnergistics/pull/243)
- 移除充压一体机模板要求并调整福鲁伊集合晶体管配方 by @fish1145 in [#236](https://github.com/fish1145/DataEnergistics/pull/236)
- 调整内容平衡并完善客户端表现 by @QiuYe-123 in [#245](https://github.com/fish1145/DataEnergistics/pull/245)
- 支持上传面板展开组内供应器 by @QiuYe-123 in [#248](https://github.com/fish1145/DataEnergistics/pull/248)
- 新增独立合成计划树与确认页面 by @QiuYe-123 in [#252](https://github.com/fish1145/DataEnergistics/pull/252)
- 优化合成树布局与线路渲染 by @QiuYe-123 in [#260](https://github.com/fish1145/DataEnergistics/pull/260)
- 调整数据重组器与材料获取配方 by @fish1145 in [#266](https://github.com/fish1145/DataEnergistics/pull/266)
- 移植 ME 光束成型器并支持聚能升级 by @QiuYe-123 in [#251](https://github.com/fish1145/DataEnergistics/pull/251)
- 完善异步处理工厂模型与配方 by @fish1145 in [#264](https://github.com/fish1145/DataEnergistics/pull/264)
- 扩展充压一体机模式与配方兼容 by @fish1145 in [#262](https://github.com/fish1145/DataEnergistics/pull/262)
- 接入外部装配与反应配方 by @fish1145 in [#263](https://github.com/fish1145/DataEnergistics/pull/263)
- 完善紫水晶粉与残存数据晶体内容 by @fish1145 in [#265](https://github.com/fish1145/DataEnergistics/pull/265)
- 开放机器容量与样板上传事务 API by @QiuYe-123 in [#268](https://github.com/fish1145/DataEnergistics/pull/268)
- 使用 NBT 重构 XEI 多方块页面 by @fish1145 in [#269](https://github.com/fish1145/DataEnergistics/pull/269)
- 新增 Trinity CPU 专用合成计划确认页 by @QiuYe-123 in [#271](https://github.com/fish1145/DataEnergistics/pull/271)
- 完善 ME 太阳能板连接外观与共享储能 by @fish1145 in [#270](https://github.com/fish1145/DataEnergistics/pull/270)

### Fixed

- 修复 Trinity 合成进度、CPU 状态与 LDLib2 界面 by @QiuYe-123 in [#220](https://github.com/fish1145/DataEnergistics/pull/220)
- 调整样板管理搜索框占位文字与字号 by @QiuYe-123 in [#223](https://github.com/fish1145/DataEnergistics/pull/223)
- 修复样板供应器阻挡模式批量派发 by @QiuYe-123 in [#221](https://github.com/fish1145/DataEnergistics/pull/221)
- 修复数位化陨石压印模板掉落 by @QiuYe-123 in [#224](https://github.com/fish1145/DataEnergistics/pull/224)
- 修复 Trinity 循环发配数量与多样板并发 by @QiuYe-123 in [#228](https://github.com/fish1145/DataEnergistics/pull/228)
- 为 Trinity 交换仓增加服务相关 AE 耗电与频道占用 by @QiuYe-123 in [#229](https://github.com/fish1145/DataEnergistics/pull/229)
- 修复数据充压机流体槽误触发配方查看 by @QiuYe-123 in [#232](https://github.com/fish1145/DataEnergistics/pull/232)
- 修复 ME Controller 拆除导致的服务端崩溃 by @QiuYe-123 in [#239](https://github.com/fish1145/DataEnergistics/pull/239)
- 修正空三位一体单元连接纹理引用 by @QiuYe-123 in [#240](https://github.com/fish1145/DataEnergistics/pull/240)
- 优化 Trinity 规划的超时回退、模型与缓存 by @QiuYe-123 in [#244](https://github.com/fish1145/DataEnergistics/pull/244)
- 修正并加速 Trinity 确定性环规划 by @QiuYe-123 in [#247](https://github.com/fish1145/DataEnergistics/pull/247)
- 持久化样板配方信息并修正上传排序与滚轮 by @QiuYe-123 in [#250](https://github.com/fish1145/DataEnergistics/pull/250)
- 修复循环缺料的快速可行性求解并清理冗余判断 by @QiuYe-123 in [#254](https://github.com/fish1145/DataEnergistics/pull/254)
- 修复大型合成树展开与渲染并完善图像导出 by @QiuYe-123 in [#255](https://github.com/fish1145/DataEnergistics/pull/255)
- 修复 Trinity 大数缺料误判与缺种子规划性能 by @QiuYe-123 in [#257](https://github.com/fish1145/DataEnergistics/pull/257)
- 修复 Trinity 缓存清理与异步发配异常 by @QiuYe-123 in [#258](https://github.com/fish1145/DataEnergistics/pull/258)
- 修复三位一体主机运行外观并适配 JEI 提示接口 by @QiuYe-123 in [#259](https://github.com/fish1145/DataEnergistics/pull/259)
- 修正三位一体数据核心发光模型 by @fish1145 in [#267](https://github.com/fish1145/DataEnergistics/pull/267)
- 移动冲压一体机 XEI 模式图标 by @QiuYe-123 in [#272](https://github.com/fish1145/DataEnergistics/pull/272)
- 恢复三位一体核心正面花朵 by @QiuYe-123 in [#273](https://github.com/fish1145/DataEnergistics/pull/273)
- 升级 JEI 与 LDLib 并适配新版槽位绑定 by @QiuYe-123 in [#275](https://github.com/fish1145/DataEnergistics/pull/275)
- 右移冲压一体机 JEI/EMI 模式按钮 by @fish1145 in [#276](https://github.com/fish1145/DataEnergistics/pull/276)
- 修复忽略 NBT 产物的规划与连续合成 by @QiuYe-123 in [#277](https://github.com/fish1145/DataEnergistics/pull/277)
- 修复新版 JEI 配方填充提示崩溃 by @QiuYe-123 in [#278](https://github.com/fish1145/DataEnergistics/pull/278)

### Changed

- 重命名数位化磁盘及其注册 ID by @QiuYe-123 in [#225](https://github.com/fish1145/DataEnergistics/pull/225)
- 重构配置分类并直接使用 Configuration 实例 by @QiuYe-123 in [#227](https://github.com/fish1145/DataEnergistics/pull/227)
- 整理集成目录并重构 Tower 能量端点 by @QiuYe-123 in [#231](https://github.com/fish1145/DataEnergistics/pull/231)
- 将数据资源显示名统一为二进制 by @QiuYe-123 in [#243](https://github.com/fish1145/DataEnergistics/pull/243)
- 更新 1.21.1 开发依赖并移除 JUnit 测试 by @QiuYe-123 in [#246](https://github.com/fish1145/DataEnergistics/pull/246)
- 清理 Trinity 规划与样板面板内部状态 by @QiuYe-123 in [#249](https://github.com/fish1145/DataEnergistics/pull/249)
- 清理过时兼容并补齐 3.1.3 升级映射 by @QiuYe-123 in [#256](https://github.com/fish1145/DataEnergistics/pull/256)

 
## Version [v3.1.3](https://github.com/fish1145/DataEnergistics/compare/v3.1.2-1.21...v3.1.3-1.21)
### Fixed

- 修复数据均分塔互联与共享状态 by @QiuYe-123 in [#215](https://github.com/fish1145/DataEnergistics/pull/215)
- 修复样板管理子界面打开失败 by @QiuYe-123 in [#216](https://github.com/fish1145/DataEnergistics/pull/216)

### Changed

- 简化 JEI 配方转移方法选择器 by @QiuYe-123 in [#217](https://github.com/fish1145/DataEnergistics/pull/217)

 
## Version [v3.1.2](https://github.com/fish1145/DataEnergistics/compare/v3.1.1-1.21...v3.1.2-1.21)
### Added

- 完善三位一体进度条与管理界面布局 by @QiuYe-123 in [#209](https://github.com/fish1145/DataEnergistics/pull/209)
- 区分主世界与陨石集群生成密度 by @QiuYe-123 in [#212](https://github.com/fish1145/DataEnergistics/pull/212)
- 支持切换样板编码终端槽位逻辑 by @QiuYe-123 in [#213](https://github.com/fish1145/DataEnergistics/pull/213)

### Fixed

- 修复样板编码终端同步字段访问 by @QiuYe-123 in [#211](https://github.com/fish1145/DataEnergistics/pull/211)

### Changed

- 优化数据拟生场运行时性能 by @QiuYe-123 in [#210](https://github.com/fish1145/DataEnergistics/pull/210)

 
## Version [v3.1.1](https://github.com/fish1145/DataEnergistics/compare/v3.1.0-1.21...v3.1.1-1.21)
### Added

- 更新 1.21.1 开发与模组依赖 by @QiuYe-123 in [#199](https://github.com/fish1145/DataEnergistics/pull/199)
- 支持编码样板产物动态回收与下游发配 by @QiuYe-123 in [#200](https://github.com/fish1145/DataEnergistics/pull/200)

### Fixed

- 修复数据拟生场动态加速卡进度越界崩溃 by @QiuYe-123 in [#205](https://github.com/fish1145/DataEnergistics/pull/205)
- 修复编码终端传输与数据重组器持久化 by @QiuYe-123 in [#206](https://github.com/fish1145/DataEnergistics/pull/206)
- 避免分配塔无效FE快照导致崩溃 by @QiuYe-123 in [#207](https://github.com/fish1145/DataEnergistics/pull/207)

### Changed

- 移除 Universal Terminal 旧兼容 API by @QiuYe-123 in [#203](https://github.com/fish1145/DataEnergistics/pull/203)
- 分类内部包结构并统一 JSpecify 空性契约 by @QiuYe-123 in [#204](https://github.com/fish1145/DataEnergistics/pull/204)

 
## Version [v3.1.0](https://github.com/fish1145/DataEnergistics/compare/v3.0.3-1.21...v3.1.0-1.21)
### Added

- 移除样板上传主方块校验 by @QiuYe-123 in [#194](https://github.com/fish1145/DataEnergistics/pull/194)
- 修复 Trinity 精确缺料与无容量派发 by @QiuYe-123 in [#195](https://github.com/fish1145/DataEnergistics/pull/195)
- 支持自定义搜索适配 JECh 并清理外部测试依赖 by @QiuYe-123 in [#197](https://github.com/fish1145/DataEnergistics/pull/197)

### Fixed

- 修复 Trinity 计划与 AE2 Crafting Tree 兼容 by @QiuYe-123 in [#191](https://github.com/fish1145/DataEnergistics/pull/191)
- 重写样板供应器上下文排序 by @QiuYe-123 in [#192](https://github.com/fish1145/DataEnergistics/pull/192)
- 修复样板编码预览渲染层级 by @QiuYe-123 in [#193](https://github.com/fish1145/DataEnergistics/pull/193)
- 修复 Trinity 精确缺料与无容量派发 by @QiuYe-123 in [#195](https://github.com/fish1145/DataEnergistics/pull/195)
- 修复 Trinity 派发与数据重组器容量 by @QiuYe-123 in [#196](https://github.com/fish1145/DataEnergistics/pull/196)
- 支持自定义搜索适配 JECh 并清理外部测试依赖 by @QiuYe-123 in [#197](https://github.com/fish1145/DataEnergistics/pull/197)

### Changed

- UI重做 by @QiuYe-123 in [#185](https://github.com/fish1145/DataEnergistics/pull/185)


## Version [v3.0.3](https://github.com/fish1145/DataEnergistics/compare/v3.0.2-1.21...v3.0.3-1.21)
### Added

- 修复 AppFlux 网络缓存保存并兼容 MI 能量 by @QiuYe-123 in [#188](https://github.com/fish1145/DataEnergistics/pull/188)
- 移除 UselessMod 旧样板供应器注册 by @QiuYe-123 in [#189](https://github.com/fish1145/DataEnergistics/pull/189)

### Fixed

- 修复 AppFlux 网络缓存保存并兼容 MI 能量 by @QiuYe-123 in [#188](https://github.com/fish1145/DataEnergistics/pull/188)
- 移除 UselessMod 旧样板供应器注册 by @QiuYe-123 in [#189](https://github.com/fish1145/DataEnergistics/pull/189)

### Changed

- 更新项目首页并迁移至 AGPLv3 by @QiuYe-123 in [#184](https://github.com/fish1145/DataEnergistics/pull/184)

 
## Version [v3.0.2](https://github.com/fish1145/DataEnergistics/compare/v3.0.1-1.21...v3.0.2-1.21)
### Added

- 修正合成计划耗时缓存语义 by @QiuYe-123 in [#178](https://github.com/fish1145/DataEnergistics/pull/178)

### Fixed

- 修复三位一体自动搭建的服务端定义同步 by @QiuYe-123 in [#180](https://github.com/fish1145/DataEnergistics/pull/180)
- 修复 JEI 与 EMI 配方转移的编码模式竞态 by @QiuYe-123 in [#181](https://github.com/fish1145/DataEnergistics/pull/181)
- 修复三位一体计算缓存的 bypass 发布竞态 by @QiuYe-123 in [#182](https://github.com/fish1145/DataEnergistics/pull/182)

 
## Version [v3.0.1](https://github.com/fish1145/DataEnergistics/compare/v3.0.0-1.21...v3.0.1-1.21)
### Changed

- 整理 3.0.x 包结构、公开 API 与集成运行边界 by @QiuYe-123 in [#176](https://github.com/fish1145/DataEnergistics/pull/176)

 
## Version [v3.0.0](https://github.com/fish1145/DataEnergistics/compare/v2.4.3-1.21...v3.0.0-1.21)
### Added

- 接入样板上传偏好、历史排序与成功通知 by @QiuYe-123 in [#169](https://github.com/fish1145/DataEnergistics/pull/169)
- 实现三位一体 32768 公平派发与多级计算缓存 by @QiuYe-123 in [#170](https://github.com/fish1145/DataEnergistics/pull/170)

### Changed

- 实现三位一体 32768 公平派发与多级计算缓存 by @QiuYe-123 in [#170](https://github.com/fish1145/DataEnergistics/pull/170)
- 移除 AE2LT 兼容实现 by @QiuYe-123 in [#171](https://github.com/fish1145/DataEnergistics/pull/171)
- 重构扩展 API、配方转移与 Trinity/均分塔运行路径 by @QiuYe-123 in [#173](https://github.com/fish1145/DataEnergistics/pull/173)

 
## Version [v2.4.3](https://github.com/fish1145/DataEnergistics/compare/v2.4.2-1.21...v2.4.3-1.21)
### Fixed

- 修复空 AE2 网格上的三位一体 tick by @QiuYe-123 in [#167](https://github.com/fish1145/DataEnergistics/pull/167)

 
## Version [v2.4.2](https://github.com/fish1145/DataEnergistics/compare/v2.4.1-1.21...v2.4.2-1.21)
### Fixed

- 修复订单包裹虚拟完成与背面镜像 by @QiuYe-123 in [#164](https://github.com/fish1145/DataEnergistics/pull/164)
- 移除旧配置迁移并改用原生默认值 by @QiuYe-123 in [#165](https://github.com/fish1145/DataEnergistics/pull/165)

 
## Version [v2.4.1](https://github.com/fish1145/DataEnergistics/compare/v2.4.0-1.21...v2.4.1-1.21)
### Fixed

- 修复三位一体执行状态恢复与失败回收 by @QiuYe-123 in [#161](https://github.com/fish1145/DataEnergistics/pull/161)

 
## Version [v2.4.0](https://github.com/fish1145/DataEnergistics/compare/v2.3.2-1.21...v2.4.0-1.21)
### Added

- 重构数据机器交互与 Trinity 核心集成 by @fish1145 in [#138](https://github.com/fish1145/DataEnergistics/pull/138)
- 修复数据散射聚合与 ME 真空能量能力 by @fish1145 in [#139](https://github.com/fish1145/DataEnergistics/pull/139)
- 扩展数据流元件回响存储与回响产出平衡 by @QiuYe-123 in [#146](https://github.com/fish1145/DataEnergistics/pull/146)
- 调整监守者声波回响捕获机制 by @fish1145 in [#148](https://github.com/fish1145/DataEnergistics/pull/148)
- 扩展数据重组器并行升级与存储容量 by @fish1145 in [#149](https://github.com/fish1145/DataEnergistics/pull/149)
- 新增订单包裹与 CPU 虚拟完成接入 by @QiuYe-123 in [#151](https://github.com/fish1145/DataEnergistics/pull/151)
- 将范围框迁移到持久世界渲染 by @QiuYe-123 in [#154](https://github.com/fish1145/DataEnergistics/pull/154)
- 优化生物拟生场产出模拟性能 by @QiuYe-123 in [#158](https://github.com/fish1145/DataEnergistics/pull/158)

### Fixed

- 修复 AE2LT 非 CPU 兼容问题 (#144) by @QiuYe-123 in [#145](https://github.com/fish1145/DataEnergistics/pull/145)
- 修复普通世界 AE2 陨石重复生成 by @QiuYe-123 in [#150](https://github.com/fish1145/DataEnergistics/pull/150)
- 修复数据溢出导致的问题 by @QiuYe-123 in [#152](https://github.com/fish1145/DataEnergistics/pull/152)
- 修复 JEI 与 EMI 自定义资源注册 by @QiuYe-123 in [#155](https://github.com/fish1145/DataEnergistics/pull/155)
- 修复数位陨石罗盘与陨石掉落逻辑 by @QiuYe-123 in [#156](https://github.com/fish1145/DataEnergistics/pull/156)
- 修复三位一体存储 tooltip 数量格式 by @QiuYe-123 in [#157](https://github.com/fish1145/DataEnergistics/pull/157)

### Changed

- 完成缺陷审计修复 by @QiuYe-123 in [#140](https://github.com/fish1145/DataEnergistics/pull/140)
- 调整数据平衡、回响与母岩生成 by @QiuYe-123 in [#141](https://github.com/fish1145/DataEnergistics/pull/141)
- 新增访问仓样板管理、搜索与统一数字格式 by @QiuYe-123 in [#143](https://github.com/fish1145/DataEnergistics/pull/143)
- 修复 AE2LT 非 CPU 兼容问题 (#144) by @QiuYe-123 in [#145](https://github.com/fish1145/DataEnergistics/pull/145)
- 重构数据均分塔虚拟频道与 FE 均分 by @QiuYe-123 in [#147](https://github.com/fish1145/DataEnergistics/pull/147)
- 重构 Trinity CPU 派发并实现增殖循环规划与执行 by @QiuYe-123 in [#142](https://github.com/fish1145/DataEnergistics/pull/142)
- 迁移配置系统到 Configuration by @QiuYe-123 in [#153](https://github.com/fish1145/DataEnergistics/pull/153)

 
## Version [v2.3.2](https://github.com/fish1145/DataEnergistics/compare/v2.3.1-1.21...v2.3.2-1.21)
### Added

- 适配龙之研究龙球并优化数据均分塔能量传输 by @QiuYe-123 in [#136](https://github.com/fish1145/DataEnergistics/pull/136)

 
## Version [v2.3.1](https://github.com/fish1145/DataEnergistics/compare/v2.3.0-1.21...v2.3.1-1.21)
### Fixed

- 修复数据捕捉球聚合与 JEI 配方显示 by @QiuYe-123 in [#128](https://github.com/fish1145/DataEnergistics/pull/128)
- 修复专用服务器样板终端打开失败 by @QiuYe-123 in [#129](https://github.com/fish1145/DataEnergistics/pull/129)
- 修复数据均分塔超过32频道输出 by @QiuYe-123 in [#130](https://github.com/fish1145/DataEnergistics/pull/130)
- 修复数据充能台 Capability 交互 by @QiuYe-123 in [#131](https://github.com/fish1145/DataEnergistics/pull/131)
- 修复量子缠绕态奇点组件配方 by @QiuYe-123 in [#132](https://github.com/fish1145/DataEnergistics/pull/132)
- 修复样板上传搜索与改名输入交互 by @QiuYe-123 in [#133](https://github.com/fish1145/DataEnergistics/pull/133)
- 修复 ME 太阳能板贴片双向合成 by @QiuYe-123 in [#134](https://github.com/fish1145/DataEnergistics/pull/134)

 
## Version [v2.3.0](https://github.com/fish1145/DataEnergistics/compare/v2.2.0-1.21...v2.3.0-1.21)
### Added

- 优化数据拟态场生物掉落延迟 by @QiuYe-123 in [#122](https://github.com/fish1145/DataEnergistics/pull/122)

### Fixed

- 修复样板上传后编码槽未清空 by @QiuYe-123 in [#121](https://github.com/fish1145/DataEnergistics/pull/121)
- 优化数据拟态场生物掉落延迟 by @QiuYe-123 in [#122](https://github.com/fish1145/DataEnergistics/pull/122)
- 修复 AE 超大存储数量溢出 by @QiuYe-123 in [#123](https://github.com/fish1145/DataEnergistics/pull/123)
- 修复数据拟态场容器与 BHC 掉落输出 by @QiuYe-123 in [#124](https://github.com/fish1145/DataEnergistics/pull/124)
- 优化 Trinity CPU 下单计算性能 by @QiuYe-123 in [#126](https://github.com/fish1145/DataEnergistics/pull/126)

### Changed

- 迁移多方块与舱室 UI 至 LDLib2 by @QiuYe-123 in [#99](https://github.com/fish1145/DataEnergistics/pull/99)

 
## Version [v2.2.0](https://github.com/fish1145/DataEnergistics/compare/v2.1.1-1.21...v2.2.0-1.21)
### Added

- [1.21] Add Fish_Dan doll variants and refresh Guide/UI integration by @fish1145 in [#107](https://github.com/fish1145/DataEnergistics/pull/107)
- Sync AE2 guide items-blocks-machines structure between English and zh_cn by @fish1145 in [#108](https://github.com/fish1145/DataEnergistics/pull/108)
- 调整数据拟态场平衡并完善 AE2 Guide by @fish1145 in [#114](https://github.com/fish1145/DataEnergistics/pull/114)

### Fixed

- 修复数据均分塔连接 AE 部件 by @QiuYe-123 in [#103](https://github.com/fish1145/DataEnergistics/pull/103)
- Fix output side screen button directions by @fish1145 in [#109](https://github.com/fish1145/DataEnergistics/pull/109)
- 修复 Trinity CPU 外部机器容量合并发配 by @QiuYe-123 in [#112](https://github.com/fish1145/DataEnergistics/pull/112)
- 修复通用终端打开样板编码终端崩溃 by @QiuYe-123 in [#113](https://github.com/fish1145/DataEnergistics/pull/113)
- 升级 LDLib2 与 ECO 并修复渲染注入 by @QiuYe-123 in [#116](https://github.com/fish1145/DataEnergistics/pull/116)
- 修复合成数据重组器时消耗数据捕捉球 by @QiuYe-123 in [#117](https://github.com/fish1145/DataEnergistics/pull/117)

### Changed

- 迁移数据重组器 UI 至 LDLib2 并升级 EMI by @QiuYe-123 in [#106](https://github.com/fish1145/DataEnergistics/pull/106)


## Version [v2.1.1](https://github.com/fish1145/DataEnergistics/compare/v2.1.0-1.21...v2.1.1-1.21)
### Added

- 优化高并行合成的容量合并发配 by @QiuYe-123 in [#100](https://github.com/fish1145/DataEnergistics/pull/100)

 
## Version [v2.1.0](https://github.com/fish1145/DataEnergistics/compare/v2.0.0-1.21...v2.1.0-1.21)
### Added

- 补充数据捕捉球合成提示 by @QiuYe-123 in [#68](https://github.com/fish1145/DataEnergistics/pull/68)
- 移除外部 AE 界面覆盖 by @QiuYe-123 in [#70](https://github.com/fish1145/DataEnergistics/pull/70)
- 实现通用舱室部件接入 by @QiuYe-123 in [#72](https://github.com/fish1145/DataEnergistics/pull/72)
- 重新接入通用舱室部件 by @QiuYe-123 in [#74](https://github.com/fish1145/DataEnergistics/pull/74)
- 修正数据电路板压印配方 by @QiuYe-123 in [#76](https://github.com/fish1145/DataEnergistics/pull/76)
- Rename Trinity Data Core and add Data Extractor display filtering by @fish1145 in [#78](https://github.com/fish1145/DataEnergistics/pull/78)
- 实现 ME 吸尘器物品、界面与动态渲染 by @fish1145 in [#79](https://github.com/fish1145/DataEnergistics/pull/79)
- 新增三位一体结构核心方块 by @QiuYe-123 in [#77](https://github.com/fish1145/DataEnergistics/pull/77)
- 支持佩戴均分连接器绑定设备 by @QiuYe-123 in [#83](https://github.com/fish1145/DataEnergistics/pull/83)
- Add 1M-256M data flow cell tiers and polish Data Capture Ball transform flow by @fish1145 in [#88](https://github.com/fish1145/DataEnergistics/pull/88)
- 优化 Trinity 合成运行时与能力同步 by @QiuYe-123 in [#87](https://github.com/fish1145/DataEnergistics/pull/87)
- 优化 Trinity 重载重连与合成发配性能 by @QiuYe-123 in [#91](https://github.com/fish1145/DataEnergistics/pull/91)
- Add meteorite cluster dimension and reorganize worldgen and recipe data by @fish1145 in [#92](https://github.com/fish1145/DataEnergistics/pull/92)
- 新增数位湮灭体黑球光效与区块强加载 by @QiuYe-123 in [#93](https://github.com/fish1145/DataEnergistics/pull/93)
- 优化 Trinity 样板缓存与合成发配 by @QiuYe-123 in [#94](https://github.com/fish1145/DataEnergistics/pull/94)
- 重新导出 Trinity 主结构 by @QiuYe-123 in [#96](https://github.com/fish1145/DataEnergistics/pull/96)

### Fixed

- 优化数据拟生场 AE 输出 by @QiuYe-123 in [#66](https://github.com/fish1145/DataEnergistics/pull/66)
- 修复极限承载接口拆除掉落 by @QiuYe-123 in [#67](https://github.com/fish1145/DataEnergistics/pull/67)
- 修复数位组构之花结构映射 by @QiuYe-123 in [#69](https://github.com/fish1145/DataEnergistics/pull/69)
- 移除外部 AE 界面覆盖 by @QiuYe-123 in [#70](https://github.com/fish1145/DataEnergistics/pull/70)
- 修复上传面板编码后机器置顶 by @QiuYe-123 in [#71](https://github.com/fish1145/DataEnergistics/pull/71)
- 重新接入通用舱室部件 by @QiuYe-123 in [#74](https://github.com/fish1145/DataEnergistics/pull/74)
- 修正 states 精灵图引用格式 by @QiuYe-123 in [#75](https://github.com/fish1145/DataEnergistics/pull/75)
- 修复 ME CPU 列表兼容 by @QiuYe-123 in [#80](https://github.com/fish1145/DataEnergistics/pull/80)
- 修正 Trinity 样板核心界面纹理 by @QiuYe-123 in [#82](https://github.com/fish1145/DataEnergistics/pull/82)
- 修复 Trinity 接入仓 AE2 链接 by @QiuYe-123 in [#84](https://github.com/fish1145/DataEnergistics/pull/84)
- 优化 Trinity 运行时与虚拟 CPU by @QiuYe-123 in [#85](https://github.com/fish1145/DataEnergistics/pull/85)
- 修正 Trinity 样板核心界面布局 by @QiuYe-123 in [#86](https://github.com/fish1145/DataEnergistics/pull/86)
- 优化 Trinity 合成运行时与能力同步 by @QiuYe-123 in [#87](https://github.com/fish1145/DataEnergistics/pull/87)
- 新增数据均分塔集线与无限速传输 by @QiuYe-123 in [#89](https://github.com/fish1145/DataEnergistics/pull/89)
- 补齐数据均分塔集成验证与直写失败处理 by @QiuYe-123 in [#90](https://github.com/fish1145/DataEnergistics/pull/90)
- 优化 Trinity 重载重连与合成发配性能 by @QiuYe-123 in [#91](https://github.com/fish1145/DataEnergistics/pull/91)
- 优化样板上传面板同类项聚合 by @QiuYe-123 in [#95](https://github.com/fish1145/DataEnergistics/pull/95)
- 修复 Advanced AE 回流与 UFO CPU 界面兼容 by @QiuYe-123 in [#97](https://github.com/fish1145/DataEnergistics/pull/97)

 
## Version [v2.0.0](https://github.com/fish1145/DataEnergistics/compare/v1.4.0-1.21...v2.0.0-1.21)
### Added

- 实现样板上传面板拖动持久化 by @QiuYe-123 in [#58](https://github.com/fish1145/DataEnergistics/pull/58)
- Add Data Disorder mob effect by @fish1145 in [#56](https://github.com/fish1145/DataEnergistics/pull/56)
- Adjust powered tiered tool energy costs by @fish1145 in [#57](https://github.com/fish1145/DataEnergistics/pull/57)
- 上传面板:提高显示层级 by @QiuYe-123 in [#59](https://github.com/fish1145/DataEnergistics/pull/59)
- Fix data ripper upgrade slots and tooltips by @QiuYe-123 in [#60](https://github.com/fish1145/DataEnergistics/pull/60)
- 修复自适应样板供应器集成与红石调谐 Mixin by @QiuYe-123 in [#62](https://github.com/fish1145/DataEnergistics/pull/62)

### Fixed

- 实现样板上传面板拖动持久化 by @QiuYe-123 in [#58](https://github.com/fish1145/DataEnergistics/pull/58)

### Changed

- 优化架构拆分、迁移 GameTest 并清理未用代码 by @QiuYe-123 in [#63](https://github.com/fish1145/DataEnergistics/pull/63)

 
## Version [v1.4.0](https://github.com/fish1145/DataEnergistics/compare/v1.3.0-1.21...v1.4.0-1.21)
### Added

- 添加aeltpp封包供应器支持 by @QiuYe-123 in [#44](https://github.com/fish1145/DataEnergistics/pull/44)
- 迁移配置弃用API by @QiuYe-123 in [#46](https://github.com/fish1145/DataEnergistics/pull/46)
- 实现竖向多方块结构系统 by @QiuYe-123 in [#49](https://github.com/fish1145/DataEnergistics/pull/49)
- 添加数据充能器配方兼容 by @QiuYe-123 in [#53](https://github.com/fish1145/DataEnergistics/pull/53)
- 添加数据核弹 by @QiuYe-123 in [#54](https://github.com/fish1145/DataEnergistics/pull/54)

### Fixed

- 修复自适应供应器过载发配兼容 by @QiuYe-123 in [#43](https://github.com/fish1145/DataEnergistics/pull/43)
- 修复EAEP重复合成样板上传拦截 by @QiuYe-123 in [#45](https://github.com/fish1145/DataEnergistics/pull/45)
- 修复数据重组器配方校验 by @QiuYe-123 in [#47](https://github.com/fish1145/DataEnergistics/pull/47)
- 修复EAEP样板合成样板重复检测 by @QiuYe-123 in [#48](https://github.com/fish1145/DataEnergistics/pull/48)
- 修复数据均分塔向互联ME控制器传能异常 by @QiuYe-123 in [#52](https://github.com/fish1145/DataEnergistics/pull/52)

 
## Version [v1.3.0](https://github.com/fish1145/DataEnergistics/compare/v1.2.0-1.21...v1.3.0-1.21)
### Added

- 适配无用之物样板上传 by @QiuYe-123 in [#12](https://github.com/fish1145/DataEnergistics/pull/12)
- 添加Mek数据水晶粉碎配方 by @QiuYe-123 in [#14](https://github.com/fish1145/DataEnergistics/pull/14)
- 添加均分塔目标传输控制 by @QiuYe-123 in [#18](https://github.com/fish1145/DataEnergistics/pull/18)
- 支持数位化存储仓内存卡保存输出设置 (#16) by @QiuYe-123 in [#20](https://github.com/fish1145/DataEnergistics/pull/20)
- 调整均分塔目标自动分流 by @QiuYe-123 in [#22](https://github.com/fish1145/DataEnergistics/pull/22)
- 支持可配置机器内存卡复制配置 by @QiuYe-123 in [#29](https://github.com/fish1145/DataEnergistics/pull/29)
- 修复均分塔AE与FE传输 by @QiuYe-123 in [#28](https://github.com/fish1145/DataEnergistics/pull/28)
- 添加生物拟生产出兼容 by @QiuYe-123 in [#32](https://github.com/fish1145/DataEnergistics/pull/32)
- 修复数据重组器合成数据球消耗 by @QiuYe-123 in [#36](https://github.com/fish1145/DataEnergistics/pull/36)
- 补充Jade设备在线状态提示 by @QiuYe-123 in [#38](https://github.com/fish1145/DataEnergistics/pull/38)
- 重构数据均分塔FE计算 by @QiuYe-123 in [#40](https://github.com/fish1145/DataEnergistics/pull/40)

### Fixed

- 修复无用之物挖掘陨石数据生成 by @QiuYe-123 in [#13](https://github.com/fish1145/DataEnergistics/pull/13)
- 修复自适应供应器过载样板无线发配 (#17) by @QiuYe-123 in [#19](https://github.com/fish1145/DataEnergistics/pull/19)
- 修复自适应供应器过载发配适配 by @QiuYe-123 in [#23](https://github.com/fish1145/DataEnergistics/pull/23)
- 修复自适应供应器过载探针模式容器预检 by @QiuYe-123 in [#24](https://github.com/fish1145/DataEnergistics/pull/24)
- 修复均分塔Oritech能量兼容 by @QiuYe-123 in [#34](https://github.com/fish1145/DataEnergistics/pull/34)
- 调整数据水晶晶簇掉落 by @QiuYe-123 in [#35](https://github.com/fish1145/DataEnergistics/pull/35)
- 修复均分连接器副手放置绑定 by @QiuYe-123 in [#37](https://github.com/fish1145/DataEnergistics/pull/37)

 
## Version [v1.2.0](https://github.com/fish1145/DataEnergistics/compare/v1.1.0-1.21...v1.2.0-1.21)

### New Features

- Added Data Sanctum portal mode: the station portal now opens the `data_energistics:data_sanctum` dimension, supports bidirectional teleporting, persists return portal positions, and renders the return-side portal model.
- Added the Data Charger and Extended Data Charger, including block entities, client renderers, Jade integration, loot tables, models, textures, and translations.
- Added the Digital Meteorite Compass with server/client payloads, meteorite lookup cache, custom item model, guide entries, and target structure tags.
- Expanded Data Sanctum station controls with status switching, additional mode UI, and black hole mode behavior.
- Added the Data Sanctum Interface part and upgrade support, including upgrade textures, fixed-size upgrade inventory hooks, AE2 mixin accessors, and menu/screen integration.
- Added the Extreme Capacity Interface sheet form and upgrade-card support.
- Added FE charging support for powered energy items.
- Added Curios left/right shoulder slot data and adjusted shoulder doll rendering.
- Added data crystal budding-block tags and guide updates for data meteorite/data crystal content.

### Bug Fixes

- Fixed Data Sanctum placement crashes and AE disconnect state handling.
- Fixed Data Sanctum port reload discovery and improved ME port node connections.
- Fixed Universal Terminal switching into the Pattern Encoding Terminal.
- Fixed Data Distribution Tower Jade status for the upper block.
- Fixed the active-pull tooltip for the Extreme Capacity Interface.
- Fixed data generation positions under water.
- Fixed Data Sanctum black hole mode bottom-block consumption.
- Fixed model and GUI resource issues around the refreshed Data Sanctum assets.
- Fixed upgrade item registration ordering.

### Internal Changes

- Reworked the black hole spherical consumption flow, including centered expansion, range tuning, persisted expansion radius, dev-environment tick timing, data-flow output, and linked-player protection.
- Adjusted Data Sanctum black hole rendering.
- Adjusted Digital Meteorite Fortune yields.
- Adjusted data crystal cluster drops.
- Adjusted Extreme Capacity Interface capacity limits, page layout, and model formatting.
- Optimized AECS self-assembly product return handling.
- Limited nested Adaptive Pattern Providers.
- Adapted the crystal pickaxe for ore-copying behavior.
- Split the login server run configuration.
- Organized client resource formats and removed debug log output.

### Translation Changes

- Updated `en_us` and `zh_cn` entries for the new blocks, items, portal, compass, charger, upgrades, and UI states.

### Other Changes

- Ran Spotless formatting passes across the release range.
