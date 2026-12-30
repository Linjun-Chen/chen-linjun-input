// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Navigation state only. No account, folder, learned text or pending operation is saved here. */
internal class SyncPanels(simple: String? = null, full: String? = null) {
    enum class Area(val zh: String, val en: String, val aliases: String) {
        DRIVE("Google Drive 云同步", "Google Drive sync",
            "自动同步 云盘同步 云端硬盘 谷歌硬盘 无线同步 不用数据线 换手机同步 连接云盘 断开同步 共享词频 同步失败怎么办 cloud sync wireless sync connect disconnect without cable"),
        USB("用 USB 同步", "USB sync",
            "USB 同步 插线 电脑连线 数据线同步 没网 离线同步 交换目录 下载文件夹 文件传输 有线同步 自动检查 电脑词频 folder cable sync offline transfer wired"),
        DICTIONARY("词典与常用语", "Dictionary and phrases",
            "我的词典 词典与短语 自定义短语 个人词典 加词 怎么加一个词 姓名 简写 学过的词 我的常用语 personal dictionary my phrases shortcut add a name"),
        BACKUP("备份和恢复", "Backup and restore",
            "备份常用语 恢复备份 导出备份 还原 从文件恢复 换新手机 换手机 迁移打包 ZIP 备份与恢复 backup file restore backup export import new phone"),
        HISTORY("同步记录与新词", "Sync history and new words",
            "同步失败 同步历史记录 最近学的词 最近7天 最近 7 天 交换记录 上次同步 词频记录 错误原因 last sync recent words failed activity"),
        MERGE("两边记录不同时", "When records differ",
            "同步规则 词频合并 按快照时间 以时间为准 选词次数 冲突 如何合并 取大 冲突处理 merge rule sync time conflict newest first selection count");

        val keywords get() = "$zh $en $aliases"
    }

    private fun read(value: String?) = Area.entries.firstOrNull { it.name == value }
    private val visible = arrayOf(read(simple), read(full))
    operator fun get(full: Boolean) = visible[if (full) 1 else 0]

    fun open(full: Boolean, key: String, toggle: Boolean = false): Boolean {
        val topic = read(key) ?: return false
        visible[if (full) 1 else 0] = if (toggle && this[full] == topic) null else topic
        return true
    }

    fun collapse(full: Boolean): Area? = this[full]?.also { visible[if (full) 1 else 0] = null }

    fun order(full: Boolean, connected: Boolean, usbReady: Boolean): List<Area> {
        val ways = if (usbReady && !connected) listOf(Area.USB, Area.DRIVE) else listOf(Area.DRIVE, Area.USB)
        return if (full) ways + listOf(Area.HISTORY, Area.DICTIONARY, Area.BACKUP, Area.MERGE)
        else listOf(Area.DICTIONARY) + ways + listOf(Area.BACKUP, Area.HISTORY, Area.MERGE)
    }
}

internal class SyncOverview(private val english: Boolean) {
    private fun t(zh: String, en: String) = if (english) en else zh

    fun drive(connected: Boolean, installed: Boolean, paused: Boolean) = when {
        connected && paused -> t("已连接 · 隐私模式已暂停同步", "Connected · Paused in private mode")
        connected -> t("已连接 · 联网后约每小时检查一次", "Connected · Checks about hourly when online")
        installed -> t("未连接 · 不用插线", "Not connected · No cable needed")
        else -> t("暂未找到 Drive · 可用 USB", "Drive unavailable · USB is an option")
    }

    fun usb(ready: Boolean, automatic: Boolean, paused: Boolean) = when {
        !ready -> t("还没选文件夹 · 可离线用", "No folder selected · Works offline")
        paused -> t("已选文件夹 · 隐私模式已暂停同步", "Folder selected · Paused in private mode")
        automatic -> t("已选文件夹 · 约每 15 分钟检查一次", "Folder selected · Checks about every 15 minutes")
        else -> t("已选文件夹 · 只手动同步", "Folder selected · Manual sync only")
    }

    fun rule(key: String) = when (key) {
        "RECENT" -> t("优先看保存时间（默认）", "Prefer the newer file (default)")
        "COUNT" -> t("按选词次数合并", "Use selection counts")
        "MAXIMUM" -> t("保留次数绝对值较大的记录", "Keep the larger absolute count")
        else -> t("查看当前规则", "Check the current rule")
    }

    fun explain(key: String) = when (key) {
        "RECENT" -> t("手机还没学到新用法、电脑文件又更新时，优先用电脑的记录。时间无法确认时，优先保留手机的记录。",
            "Prefer a newer computer file if your phone’s copy is unchanged. If the time is unclear, prefer the phone’s record.")
        "COUNT" -> t("对照两边的选词次数。电脑上已删除的词，不会因为同步就从手机上消失。",
            "Compare selection counts. A word removed on the computer won’t be removed from the phone just by syncing.")
        "MAXIMUM" -> t("比较两边记录的次数，不计正负号。删除也会留下带负号的次数，可能影响结果。",
            "Compare counts without their sign. Deletions can carry a negative count and affect the result.")
        else -> t("选择一种合并方法。", "Choose how to merge records.")
    }
}
