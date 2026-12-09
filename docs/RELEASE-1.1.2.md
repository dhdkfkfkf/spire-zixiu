# 1.1.2 — 与「花园」变异系统的兼容

## 背景

花园 mod 能把变异装到任意卡牌上。它的做法是用自己的 `MutantCard` 替换
`CardLibrary.cards` 里的同一个 `cardID`：卡还是那张卡，Java 类型却换了。

字修此前有三处按 Java 类型判断，变异后的牌全部认不出来：

| 位置 | 原来 | 变异卡上的问题 |
| --- | --- | --- |
| `glyphOf(card)` | `GLYPHS.get(card.getClass())` | class 不在表里 → 拆不了、`hasFreshWord` 看不到 |
| `isFusable(card)` / `expand(card)` | `card instanceof ComponentCard` | 变异部件不是 `ComponentCard` → 不能当合字材料 |
| `create()` / `createComponent()` | 直接 `new X()` | 绕过 `CardLibrary` → 产物没变异 |

## 修复

1. **新增 `cardID` 回查表**：`GLYPH_BY_ID`（`cardID → 字形`）与
   `COMPONENT_BY_ID`（`cardID → Component`），在注册和类加载时各建一次。
2. **识别层改为「class 优先，cardID 兜底」**：新增 `componentOf`，
   `glyphOf` / `expand` / `isFusable` / `componentCount` 全部走它。
   `glyphOf` 保持「先排除部件牌 → class 表 → cardID 回查」的顺序。
3. **产物统一经 `CardLibrary` 装饰**：`create()` / `createComponent()` 先 `new` 出原卡，
   如果同 `cardID` 的 `CardLibrary` 实现类不同，就 `makeCopy()` 那个实现。
   预览、合字产物、拆字产物、pilot 镜像共用这两个入口，因此一起生效。
4. **千 / 全 / 九书签** 的部件判定从 `instanceof ComponentCard` 改为 `componentOf`，
   变异部件也会被算进去。

实现只比较 class、不 import 花园的任何类型，对其他替换卡池的 mod 同样适用。

## 兼容性

没装花园（或该 `cardID` 没被替换）时 `live.getClass() == fresh.getClass()`，
返回刚 `new` 出来的原卡，行为与 1.1.1 完全一致。卡牌 / 遗物 / 事件 / 数值无改动。

## 验证

- `scripts/build.sh` 构建通过；字学 18 项测试、配方与关键词审计全部通过。
- 花园 + 字修的联调验收（变异部件当材料、变异字形可拆、产物带变异、预览一致、
  pilot 镜像）需在同时启用两个 mod 的环境里按验收单走一遍。
