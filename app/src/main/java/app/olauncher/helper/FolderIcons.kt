package app.olauncher.helper

import androidx.annotation.DrawableRes
import app.olauncher.R

object FolderIcons {
    data class IconOption(val key: String?, @DrawableRes val resId: Int?)

    val options: List<IconOption> = listOf(
        IconOption(null, null),
        IconOption("folder", R.drawable.ic_folder_default),
        IconOption("work", R.drawable.ic_folder_work),
        IconOption("chat", R.drawable.ic_folder_chat),
        IconOption("media", R.drawable.ic_folder_media),
        IconOption("tools", R.drawable.ic_folder_tools),
        IconOption("star", R.drawable.ic_folder_star),
        IconOption("heart", R.drawable.ic_folder_heart),
        IconOption("book", R.drawable.ic_folder_book),
        IconOption("code", R.drawable.ic_folder_code),
        IconOption("wallet", R.drawable.ic_folder_wallet),
        IconOption("health", R.drawable.ic_folder_health),
        IconOption("compass", R.drawable.ic_folder_compass),
    )

    private val map = options.associate { it.key to it.resId }

    @DrawableRes
    fun resolve(key: String?): Int? = map[key]
}
