<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_mark.png" width="112" alt="Flyna 图标" />
</p>

<h1 align="center">Flyna</h1>

<p align="center">
  <img src="https://img.shields.io/badge/ROM-ColorOS-00A862" alt="面向 ColorOS" />
  <img src="https://img.shields.io/badge/minSdk-35-3DDC84?logo=android" alt="最低 API 35" />
  <img src="https://img.shields.io/badge/libxposed-API_102-4285F4" alt="libxposed API 102" />
</p>

魅族 Flyme 的小窗，将“呼之即来，挥之即去”做得轻巧又顺手。几次简单的滑动与轻点，便能处理眼前的小事，这份细腻的巧思让人愉悦。

当前项目通过 Xposed 模块把这份即用即走的快捷交互带到 ColorOS。

## 预览

<p align="center">
  <img src="docs/images/preview.gif" width="360" alt="Flyna 交互预览" />
</p>

## 功能

- **快速唤出**：从屏幕左右下角向内或向上滑动，呼出扇形菜单，松手即可用小窗打开应用。
- **更多面板**：点击扇形里的“更多”，可打开全部工具与应用面板，并包含“最近”使用列表。
- **快捷项管理**：最多固定 6 个应用、分身、侧边栏工具或快捷方式，支持拖动排序。
- **窗外关闭**：支持单击或双击小窗外区域关闭小窗，也可关闭该功能。
- **上滑迷你窗**：快速上滑普通小窗底部横条，直接切为迷你窗。
- **贴边前台运行**：在「设置 → 小窗」中打开「小窗贴边后继续前台运行」，下次将正在使用的小窗甩到屏幕边缘时，保持当前页面的运行状态。
- **锁屏后继续运行**：可在贴边前台运行的基础上单独开启。锁屏时，Flyna 会为每个正在保持前台的小窗发送通知。展开锁屏通知，点「停止前台运行」即可让对应应用恢复系统默认的后台行为，保留贴边图标和以后使用的设置。
- **触发区调节**：左右下角可独立开关，支持调节触发弧长与弧宽，拖动滑块时实时预览范围。
- **自动暂停**：默认在横屏和游戏模式下自动暂停，退出后自动恢复，均支持单独开关。

贴边和锁屏前台运行均默认关闭，适用于 ColorOS 17 的原生贴边小窗。首次安装或升级模块后需要让 LSPosed 在系统框架中重新加载模块。锁屏通知的展示和按钮展开方式由系统通知设置决定。保持运行会增加耗电，应用仍可因失去焦点、渲染表面不可用或自身策略暂停播放。

*更多功能持续开发中。*

## 设计与实现

本项目借鉴 Flyme 的快捷交互，复刻扇形菜单的滑选体验；“更多”窗口复用 ColorOS 智能侧边栏的“全部”面板并补充“最近”分区，应用小窗仍交由系统自由窗能力启动与管理。

完整照搬另一套系统的界面，容易造成视觉与操作上的割裂；另建一套小窗能力，也会增加系统适配与后续维护的成本。因此，我们保留 Flyme 的交互巧思，同时沿用 ColorOS 的界面与窗口能力，让这份体验自然融入当前系统。

## 致谢

- [Flyme](https://www.flyme.com/)：感谢其小窗细腻的设计与交互巧思。
- [libxposed API](https://github.com/libxposed/api)：现代 Xposed API。
- [Miuix](https://github.com/compose-miuix-ui/miuix)：UI 组件库。

## 许可证

本项目基于 GPL-3.0 开源，详情请参阅 [LICENSE](LICENSE)。
