package com.rzh.valo.data

/**
 * 队伍在一场对阵中的位置：1 主队 · 2 客队 · 0 不在场。
 * 优先按跨场次稳定的战队 ID 匹配，其次队标，最后忽略大小写匹配队名/简称。
 */
fun VersusInfo?.teamSide(
    teamId: String?,
    icons: Collection<String> = emptyList(),
    names: Collection<String> = emptyList(),
): Int {
    if (this == null) return 0
    val normalizedId = teamId?.takeIf { it.isNotBlank() }
    val normalizedIcons = icons.filter { it.isNotBlank() }.toSet()
    val normalizedNames = names.filter { it.isNotBlank() }.map { it.lowercase() }.toSet()

    fun same(a: Participant): Boolean {
        if (normalizedId != null && a.id != null && a.id == normalizedId) return true
        if (a.icon != null && a.icon in normalizedIcons) return true
        if (normalizedNames.isEmpty()) return false
        val candidateNames = listOfNotNull(a.nameMain, a.nameShort)
            .filter { it.isNotBlank() }
            .map { it.lowercase() }
        return candidateNames.any { it in normalizedNames }
    }

    if (mainCamp?.firstOrNull()?.let(::same) == true) return 1
    if (guestCamp?.firstOrNull()?.let(::same) == true) return 2
    return 0
}

/** 便捷重载：直接以 [Participant] 匹配 */
fun VersusInfo?.teamSide(team: Participant): Int = teamSide(
    teamId = team.id,
    icons = listOfNotNull(team.icon),
    names = listOfNotNull(team.nameMain, team.nameShort),
)
