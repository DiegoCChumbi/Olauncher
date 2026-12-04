package app.olauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeItemsRepositoryTest {

    @Test
    fun serializeAndDeserialize_preservesAppsFoldersAndIcons() {
        val items = listOf(
            HomeItem.AppItem(
                id = "app-1",
                label = "Messages",
                packageName = "com.android.messaging",
                activityClassName = "MainActivity",
                userString = "UserHandle{0}",
                isShortcut = false,
                shortcutId = ""
            ),
            HomeItem.FolderItem(
                id = "folder-1",
                name = "Work",
                iconKey = "work",
                apps = listOf(
                    HomeItem.AppItem(
                        id = "app-2",
                        label = "Mail",
                        packageName = "com.example.mail",
                        isShortcut = true,
                        shortcutId = "sc-1"
                    )
                )
            ),
            HomeItem.FolderItem(
                id = "folder-2",
                name = "Plain",
                iconKey = null,
                apps = emptyList()
            )
        )

        val json = HomeItemsRepository.serializeItems(items)
        val restored = HomeItemsRepository.deserializeItems(json)

        assertEquals(3, restored.size)
        val first = restored[0] as HomeItem.AppItem
        assertEquals("Messages", first.label)
        assertEquals("com.android.messaging", first.packageName)

        val workFolder = restored[1] as HomeItem.FolderItem
        assertEquals("Work", workFolder.name)
        assertEquals("work", workFolder.iconKey)
        assertEquals(1, workFolder.apps.size)
        assertEquals("Mail", workFolder.apps[0].label)
        assertTrue(workFolder.apps[0].isShortcut)
        assertEquals("sc-1", workFolder.apps[0].shortcutId)

        val plainFolder = restored[2] as HomeItem.FolderItem
        assertEquals("Plain", plainFolder.name)
        assertNull(plainFolder.iconKey)
        assertTrue(plainFolder.apps.isEmpty())
    }

    @Test
    fun deserializeInvalidJson_returnsEmptyList() {
        assertTrue(HomeItemsRepository.deserializeItems("").isEmpty())
        assertTrue(HomeItemsRepository.deserializeItems("{not valid").isEmpty())
    }
}
