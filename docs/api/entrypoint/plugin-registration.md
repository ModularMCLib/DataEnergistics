# 插件注册

公共扩展入口实现 `DataEnergisticsPlugin`，使用 `@DataEnergisticsEntrypoint` 标记，并通过 `DataEnergisticsRegistry` 选择需要的注册接口。

## 最小入口

```java
package com.example.integration;

import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsEntrypoint;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsPlugin;
import com.fish_dan_.data_energistics.api.entrypoint.DataEnergisticsRegistry;

@DataEnergisticsEntrypoint
public final class ExampleDataEnergisticsPlugin implements DataEnergisticsPlugin {

    public ExampleDataEnergisticsPlugin() {}

    @Override
    public void register(DataEnergisticsRegistry registry) {
        // 从 registry 获取所需 facet 并在此声明扩展。
    }
}
```

入口必须满足以下条件：

- 是 `public` concrete class；
- 实现 `DataEnergisticsPlugin`；
- 有 `public` 无参构造器；
- 类上存在 `@DataEnergisticsEntrypoint`；
- 构造和 `register` 不依赖世界或运行中的服务器状态。

扫描器从 NeoForge bytecode scan data 发现入口，不要求手工注册入口类名。候选按 owning mod ID 和类名排序后加载。

## Registry facets

`DataEnergisticsRegistry` 当前提供：

| Facet | 用途 |
| --- | --- |
| `aeKeyTypes()` | AE2 资源键类型 |
| `dataProductionResources()` | 数据提取和拟态生产使用的资源键 |
| `digitalSupplyInterfaces()` | 数位化供应接口适配 |
| `universalTerminals()` | Universal Terminal 定义 |
| `patternProviders()` | provider 元数据、factory 和 lifecycle callback |
| `craftingMachines()` | 外部机器容量观察与样板上传事务 |
| `adaptivePatternProviders()` | adaptive provider definition |
| `trinityPatternRecipes()` | Trinity pattern recipe-ID resolver |
| `virtualCrafting()` | virtual crafting output adapter |
| `recipeMatching()` | 全局输入／输出材料角色与原生标签声明，见[三态匹配](../crafting/item-matching.md) |
| `dynamicCraftingOutputs()` | 动态产物声明及结算适配 |
| `reusableInputs()` | 可复用输入规则 |
| `packagedCrafting()` | 原生机器封包执行适配；独立于全局匹配规则 |
| `trinityPatternSearch()` | Trinity 样板搜索词贡献 |
| `towerEnergyIntegrations()` | 能量塔端点集成 |

通过这些接口声明扩展即可。

## 注册时机

公共入口在模组构造期间运行。每次注册调用直接写入对应功能的注册表。构造或注册失败时，模组加载会报告入口类和所属模组。

在 `register` 回调期间使用注册接口。注册 ID 使用本模组的命名空间，持久化名称和机器适配器 ID 在更新后也应保持稳定。

可选依赖的入口写法见[可选模组加载](optional-mod-loading.md)。

## 客户端注册阶段

客户端扩展使用同一个 `@DataEnergisticsEntrypoint`，设置 `clientOnly = true`，并实现 `DataEnergisticsClientPlugin`。回调接收 `DataEnergisticsClientRegistry`。

- `adaptivePatternProviderToolbar()` 和 `patternProviderScreens()` 注册客户端控件和界面工厂。 [Adaptive 工具栏注册](../adaptive-pattern-provider/toolbar-registration.md) · [运行时类型注册](../pattern-provider/runtime-registration.md)
- `registerPatternInfo` 为加工样板的 **转移信息** 右键菜单添加配方类型和配方 ID。服务端编码器需要支持该配方。
- `registerPatternRecipeTransfer` 向 JEI 与 EMI 提供原生配方 ID、材料或成品。要求保留投料顺序的配方可以提供整组有序槽位。

扫描器在类加载前匹配 `clientOnly` 和 `requiredMods`，然后在客户端 setup 的排队任务中调用客户端入口。

需要访问查看器自身的 handler 注册表时，可以使用 `@DataEnergisticsJeiEntrypoint` 或 `@DataEnergisticsEmiEntrypoint`。注册直接交给当前查看器回调，查看器重载后会重新调用入口。
