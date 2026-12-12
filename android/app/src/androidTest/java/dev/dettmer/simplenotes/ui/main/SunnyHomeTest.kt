package dev.dettmer.simplenotes.ui.main

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import dev.dettmer.simplenotes.R
import dev.dettmer.simplenotes.models.ChecklistItem
import dev.dettmer.simplenotes.models.Note
import dev.dettmer.simplenotes.models.NoteType
import dev.dettmer.simplenotes.models.childrenOf
import dev.dettmer.simplenotes.storage.FolderStore
import dev.dettmer.simplenotes.storage.NotesStorage
import dev.dettmer.simplenotes.ui.settings.SettingsViewModel
import dev.dettmer.simplenotes.ui.theme.ColorTheme
import dev.dettmer.simplenotes.ui.theme.NotePreviewLength
import dev.dettmer.simplenotes.ui.theme.SimpleNotesTheme
import dev.dettmer.simplenotes.ui.theme.ThemeMode
import dev.dettmer.simplenotes.ui.theme.ThemePreferences
import dev.dettmer.simplenotes.utils.Constants
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Runs only against the separate debug installation in the configured Android emulator. */
class SunnyHomeTest {
    @get:Rule val compose = createComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var model: MainViewModel

    @Before fun prepareHome() {
        if (androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true") {
            val configuration = android.content.res.Configuration(app.resources.configuration)
            configuration.setLocale(java.util.Locale.FRANCE)
            @Suppress("DEPRECATION")
            app.resources.updateConfiguration(configuration, app.resources.displayMetrics)
        }
        val preferences = app.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        preferences.edit().also { editor ->
            preferences.all.keys.filter { it.startsWith("folder_view_") }.forEach(editor::remove)
        }.apply()
        preferences.edit().putString(Constants.KEY_DISPLAY_MODE, "grid")
            .putBoolean("folder_drawer_locked", true)
            .putBoolean(Constants.KEY_SHOW_NOTE_TIMESTAMP, true)
            .putBoolean(Constants.KEY_SHOW_NOTE_TYPE_ICON, true)
            .putString(Constants.KEY_CUSTOM_APP_TITLE, "").apply()
        ThemePreferences.setNotePreviewLength(preferences, NotePreviewLength.STANDARD)
        prepareMediaFixtures()
        runBlocking {
            val folders = FolderStore(app)
            listOf(
                "Dossier famille",
                "Dossier travail",
                "Famille renommée",
                "Voyage été",
                "Photos voyage",
                "Glisser A",
                "Glisser B",
                "Glisser C"
            ).forEach { folders.deleteFolder(it) }
            FolderStore(app).addFolder("Personnel")
            val store = NotesStorage(app)
            store.saveNote(
                Note(
                    id = "sunny-demo-pinned",
                    title = "Idées du week-end",
                    content = "- Balade au bord de l’eau\n- Tester une nouvelle recette",
                    deviceId = "ui-test",
                    isPinned = true,
                    folderName = "Personnel"
                )
            )
            store.saveNote(
                Note(
                    id = "sunny-demo-checklist",
                    title = "Courses",
                    content = "",
                    deviceId = "ui-test",
                    noteType = NoteType.CHECKLIST,
                    checklistItems = listOf(
                        ChecklistItem(text = "Pain", isChecked = true),
                        ChecklistItem(text = "Tomates", isChecked = true),
                        ChecklistItem(text = "Café")
                    )
                )
            )
            store.saveNote(
                Note(
                    id = "sunny-demo-photo",
                    title = "Souvenirs",
                    content = "![photo](.assets/sunny-demo.jpg)",
                    deviceId = "ui-test",
                    folderName = "Personnel"
                )
            )
            store.saveNote(
                Note(
                    id = "sunny-demo-audio",
                    title = "Mémo vocal",
                    content = "[audio](.assets/sunny-demo.wav)",
                    deviceId = "ui-test"
                )
            )
        }
        ThemePreferences.setFolderDrawer(app.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE), true)
        model = MainViewModel(app)
        model.goToRoot()
        compose.setContent {
            SimpleNotesTheme(themeMode = ThemeMode.LIGHT, colorTheme = ColorTheme.YELLOW) { MainScreen(model, {}, {}, { _, _ -> }) }
        }
        compose.waitUntil(15_000) { model.isReady.value && model.sortedNotesUnfoldered.value.size >= 4 }
    }

    @Test fun captureStoreListing() {
        runBlocking {
            val store = NotesStorage(app)
            store.deleteAllNotes()
            val folders = FolderStore(app)
            folders.addFolder("Travail")
            folders.addFolder("Voyages", parentName = "Personnel")
            folders.setAppearance("Personnel", "home", "#FFF475")
            folders.setAppearance("Travail", "work", "#D7AEFB")
            folders.setAppearance("Voyages", "flight", "#A7FFEB")
            store.saveNote(
                Note(
                    id = "store-weekend",
                    title = "Idées du week-end",
                    content = "Balade au bord de l’eau\nPréparer un pique-nique\nTester une nouvelle recette",
                    deviceId = "store-demo",
                    isPinned = true,
                    folderName = "Personnel",
                    color = "#FFF475"
                )
            )
            store.saveNote(
                Note(
                    id = "store-shopping", title = "Courses", content = "", deviceId = "store-demo",
                    isPinned = true, folderName = "Personnel", color = "#CCFF90", noteType = NoteType.CHECKLIST,
                    checklistItems = listOf(
                        ChecklistItem(text = "Pain", isChecked = true),
                        ChecklistItem(text = "Tomates"),
                        ChecklistItem(text = "Café"),
                        ChecklistItem(text = "Fruits")
                    )
                )
            )
            store.saveNote(
                Note(
                    id = "store-project",
                    title = "Mon prochain projet",
                    content = "Noter les premières idées\nPréparer les étapes\nGarder du temps pour créer",
                    deviceId = "store-demo",
                    isPinned = true,
                    folderName = "Travail",
                    color = "#D7AEFB"
                )
            )
            store.saveNote(
                Note(
                    id = "store-travel",
                    title = "Escapade à la mer",
                    content = "Choisir une petite maison près de la plage.\nEmporter un livre et le carnet de voyage.",
                    deviceId = "store-demo",
                    isPinned = true,
                    folderName = "Voyages",
                    color = "#A7FFEB"
                )
            )
        }
        model.loadNotes(forceReload = true)
        compose.waitUntil(10_000) { model.notes.value.size == 4 }
        model.showFavorites()
        compose.onNodeWithText("Courses").assertIsDisplayed()
        screenshot("store-01-favoris.png")
        openFolders()
        screenshot("store-02-dossiers.png")
        compose.onNodeWithTag("home_folder_Personnel").performClick()
        compose.onNodeWithContentDescription(app.getString(R.string.home_switch_list)).performClick()
        compose.onNodeWithText("Courses").assertIsDisplayed()
        screenshot("store-03-liste.png")
        model.goToRoot()
        compose.onNodeWithContentDescription(app.getString(R.string.home_search_toggle)).performClick()
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        screenshot("store-04-recherche.png")
    }

    @Test fun favoritesStartSearchIsCompactAndFolderViewsPersistIndependently() {
        val fresh = MainViewModel(app)
        assertTrue(fresh.favoritesOnly.value)
        model.showFavorites()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("Idées du week-end").assertIsDisplayed()
        compose.onNode(hasText("Courses") and !hasSetTextAction()).assertDoesNotExist()
        model.selectAllNotes()
        assertEquals(setOf("sunny-demo-pinned"), model.selectedNotes.value)
        model.clearSelection()
        screenshot("favorites-home-0.1.11.png")
        compose.onNodeWithContentDescription(app.getString(R.string.home_search_toggle)).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Courses")
        compose.waitUntil(10_000) { model.searchQuery.value == "Courses" && model.sortedNotesUnfoldered.value.size == 1 }
        compose.onNode(hasText("Courses") and !hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithContentDescription(app.getString(R.string.home_search_toggle)).performClick()
        compose.waitUntil(10_000) { !model.searchActive.value }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        model.enterFolder("Personnel")
        compose.onNodeWithContentDescription(app.getString(R.string.home_switch_list)).performClick()
        assertEquals("list", model.displayMode.value)
        model.goToRoot()
        assertEquals("grid", model.displayMode.value)
        model.showFavorites()
        assertEquals("grid", model.displayMode.value)
        model.toggleDisplayMode()
        assertEquals("list", model.displayMode.value)
        model.enterFolder("Personnel")
        assertEquals("list", model.displayMode.value)
        val recreated = MainViewModel(app)
        assertTrue(recreated.favoritesOnly.value)
        assertEquals("list", recreated.displayMode.value)
        recreated.enterFolder("Personnel")
        assertEquals("list", recreated.displayMode.value)
        recreated.goToRoot()
        assertEquals("grid", recreated.displayMode.value)
        model.showFavorites()
        screenshot("favorites-list-0.1.11.png")
        model.setSearchQuery("")
        model.goToRoot()
        compose.onNodeWithContentDescription(app.getString(R.string.home_search_toggle)).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Souvenirs")
        compose.waitUntil(10_000) { model.sortedNotesUnfoldered.value.singleOrNull()?.title == "Souvenirs" }
        compose.onNodeWithContentDescription(app.getString(R.string.home_photo_preview)).assertIsDisplayed()
        screenshot("search-open-0.1.11.png")
    }

    @Test fun folderViewSurvivesRenameAndCanBeSetFromDrawer() {
        model.createFolder("Vue à renommer")
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Vue à renommer" } }
        openFolders()
        folderMenu("Vue à renommer", R.string.home_view_list)
        assertEquals("list", model.displayModeFor("Vue à renommer"))
        model.renameFolder("Vue à renommer", "Vue renommée")
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Vue renommée" } }
        assertEquals("list", model.displayModeFor("Vue renommée"))
        model.startSelectionWithFolder("Vue renommée")
        model.deleteSelection(true)
        compose.waitUntil(10_000) { model.folders.value.none { it.name == "Vue renommée" } }
    }

    @Test fun customizedFoldersCanBeReorderedNestedRenamedAndDeletedWithoutLosingNotes() {
        model.createFolder("Dossier famille")
        model.createFolder("Dossier travail")
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Dossier travail" } }
        openFolders()
        compose.onNodeWithContentDescription(app.getString(R.string.folder_drawer_unlock)).performClick()
        folderMenu("Dossier famille", R.string.folder_move_down)
        compose.waitUntil(10_000) {
            val roots = model.folders.value.childrenOf(null).map { it.name }
            roots.indexOf("Dossier famille") > roots.indexOf("Dossier travail")
        }
        folderMenu("Dossier famille", R.string.folder_customize)
        compose.onNodeWithText(app.getString(R.string.folder_icon_home)).performClick()
        compose.onNodeWithContentDescription(
            app.getString(
                R.string.cd_note_color_swatch,
                app.getString(R.string.note_color_yellow)
            )
        ).performScrollTo().performClick()
        compose.onNodeWithText(app.getString(R.string.folder_save_appearance)).performScrollTo().performClick()
        compose.waitUntil(10_000) {
            model.folders.value.any {
                it.name == "Dossier famille" && it.icon == "home" && it.color == "#FFF475"
            }
        }
        openFolders()
        compose.onNodeWithTag("home_folder_Dossier famille").performClick()
        openFolders()
        folderMenu("Dossier famille", R.string.folder_create_child)
        createNamedFolder("Voyage été")
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Voyage été" && it.parentName == "Dossier famille" } }
        compose.onNodeWithContentDescription(app.getString(R.string.cd_folder_card, "Voyage été")).assertIsDisplayed()
        screenshot("subfolders-home.png")
        compose.onNodeWithContentDescription(app.getString(R.string.cd_folder_card, "Voyage été")).performClick()
        compose.waitUntil(10_000) { model.currentFolder.value == "Voyage été" }
        openFolders()
        folderMenu("Voyage été", R.string.folder_create_child)
        createNamedFolder("Photos voyage")
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Photos voyage" && it.parentName == "Voyage été" } }
        compose.onNodeWithContentDescription(app.getString(R.string.folder_go_parent)).performClick()
        compose.waitUntil(10_000) { model.currentFolder.value == "Dossier famille" }
        openFolders()
        screenshot("customized-drawer.png")
        folderMenu("Dossier famille", R.string.home_rename)
        compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("Famille renommée")
        compose.onNodeWithText(app.getString(R.string.folder_rename_action)).performClick()
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Voyage été" && it.parentName == "Famille renommée" } }
        runBlocking {
            NotesStorage(app).saveNote(
                Note(
                    id = "folder-tree-note",
                    title = "Souvenir à conserver",
                    content = "Test",
                    deviceId = "ui-test",
                    folderName = "Photos voyage"
                )
            )
        }
        model.loadNotes(forceReload = true)
        compose.waitUntil(10_000) { model.notes.value.any { it.id == "folder-tree-note" } }
        openFolders()
        folderMenu("Famille renommée", R.string.home_delete_folder)
        compose.onNode(hasText(app.getString(R.string.home_delete_folder)) and hasClickAction()).performClick()
        compose.waitUntil(10_000) { model.folders.value.none { it.name in setOf("Famille renommée", "Voyage été", "Photos voyage") } }
        compose.waitUntil(10_000) { model.notes.value.any { it.id == "folder-tree-note" && it.folderName == null } }
        val saved = runBlocking { FolderStore(app).loadFolders() }
        assertEquals(model.folders.value, saved)
        model.startSelectionWithFolder("Dossier travail")
        model.deleteSelection(keepContainedNotes = true)
        compose.waitUntil(10_000) { model.folders.value.none { it.name == "Dossier travail" } }
    }

    @Test fun drawerLockBlocksDraggingAndUnlockedHandlesReorderFolders() {
        model.createFolder("Glisser A")
        model.createFolder("Glisser B")
        model.createFolder("Glisser C")
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Glisser C" } }
        openFolders()
        compose.onNodeWithContentDescription(app.getString(R.string.folder_drawer_unlock)).assertIsDisplayed()
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).assertDoesNotExist()
        val before = model.folders.value.childrenOf(null).map { it.name }
        compose.onNodeWithTag("home_folder_Glisser A").performTouchInput {
            down(center)
            advanceEventTime(700)
            moveBy(Offset(0f, 150f))
            up()
        }
        assertEquals(before, model.folders.value.childrenOf(null).map { it.name })
        compose.onNodeWithContentDescription(app.getString(R.string.folder_drawer_unlock)).performClick()
        val from = compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
        val to = compose.onNodeWithTag("folder_drag_Glisser C", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).performTouchInput {
            advanceEventTime(700)
            moveBy(Offset(0f, to - from))
            advanceEventTime(100)
            up()
        }
        val expected = before.toMutableList().apply {
            val destination = indexOf("Glisser C")
            add(destination, removeAt(indexOf("Glisser A")))
        }
        compose.waitUntil(10_000) { model.folders.value.childrenOf(null).map { it.name } == expected }
        val cancelFrom = compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
        val cancelTo = compose.onNodeWithTag("folder_drag_Glisser B", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).performTouchInput {
            advanceEventTime(700)
            moveBy(Offset(0f, cancelTo - cancelFrom))
            cancel()
        }
        compose.waitForIdle()
        assertEquals(expected, model.folders.value.childrenOf(null).map { it.name })
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).performTouchInput {
            advanceEventTime(700)
            moveBy(Offset(0f, cancelTo - cancelFrom))
            up()
        }
        val upward = expected.toMutableList().apply {
            val destination = indexOf("Glisser B")
            add(destination, removeAt(indexOf("Glisser A")))
        }
        compose.waitUntil(10_000) { model.folders.value.childrenOf(null).map { it.name } == upward }
        compose.onNodeWithContentDescription(app.getString(R.string.folder_drawer_lock)).performClick()
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).assertDoesNotExist()
        assertTrue(app.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE).getBoolean("folder_drawer_locked", false))
        screenshot("locked-drawer.png")
        compose.onNodeWithTag("home_folder_${app.getString(R.string.home_all_notes)}").performClick()
        openFolders()
        compose.onNodeWithContentDescription(app.getString(R.string.folder_drawer_unlock)).assertIsDisplayed()
        compose.onNodeWithTag("folder_drag_Glisser A", useUnmergedTree = true).assertDoesNotExist()
        listOf("Glisser A", "Glisser B", "Glisser C").forEach { name ->
            model.startSelectionWithFolder(name)
            model.deleteSelection(true)
            compose.waitUntil(10_000) { model.folders.value.none { it.name == name } }
        }
    }

    private fun folderMenu(name: String, action: Int) {
        compose.onNodeWithContentDescription(app.getString(R.string.home_folder_menu, name)).performClick()
        compose.onNodeWithText(app.getString(action)).performClick()
        compose.waitForIdle()
    }

    private fun createNamedFolder(name: String) {
        compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement(name)
        compose.onNodeWithText(app.getString(R.string.folder_create_action)).performClick()
    }

    @Test fun homeShowsMediaAndFoldersAndSupportsFolderLifecycle() {
        openFolders()
        compose.onNodeWithTag("home_folder_${app.getString(R.string.home_all_notes)}").assertIsDisplayed()
        compose.onNodeWithTag("home_folder_Personnel").assertIsDisplayed()
        screenshot("folder-drawer.png")
        compose.onNodeWithTag("home_folder_${app.getString(R.string.home_all_notes)}").performClick()
        compose.onNodeWithContentDescription(app.getString(R.string.home_photo_preview)).assertIsDisplayed()
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("0:04").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onRoot().captureToImage().asAndroidBitmap().let { image ->
            File(app.cacheDir, "sunny-home.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        compose.onNodeWithContentDescription(app.getString(R.string.home_play_audio)).performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription(app.getString(R.string.home_pause_audio)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription(app.getString(R.string.home_pause_audio)).performClick()
        openFolders()
        compose.onNodeWithTag("home_folder_Personnel").performClick()
        compose.onNode(hasText("Courses") and !hasSetTextAction()).assertDoesNotExist()
        openFolders()
        compose.onNodeWithTag("home_folder_${app.getString(R.string.home_all_notes)}").performClick()
        openFolders()
        compose.onNodeWithText(app.getString(R.string.fab_create_folder)).performClick()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("Essai dossier")
        compose.onNodeWithText(app.getString(R.string.folder_create_action)).performClick()
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Essai dossier" } }
        runBlocking {
            NotesStorage(app).saveNote(
                Note(
                    id = "sunny-demo-folder-lifecycle",
                    title = "Note à conserver",
                    content = "Cette note doit survivre à la suppression du dossier.",
                    deviceId = "ui-test",
                    folderName = "Essai dossier"
                )
            )
        }
        model.loadNotes(forceReload = true)
        compose.waitUntil(10_000) { model.notes.value.any { it.id == "sunny-demo-folder-lifecycle" } }
        openFolders()
        compose.onNodeWithContentDescription(app.getString(R.string.home_folder_menu, "Essai dossier")).performClick()
        compose.onNodeWithText(app.getString(R.string.home_rename)).performClick()
        compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("Essai renommé")
        compose.onNodeWithText(app.getString(R.string.folder_rename_action)).performClick()
        compose.waitUntil(10_000) { model.folders.value.any { it.name == "Essai renommé" } }
        compose.waitUntil(10_000) {
            model.notes.value.any {
                it.id == "sunny-demo-folder-lifecycle" && it.folderName == "Essai renommé"
            }
        }
        openFolders()
        compose.onNodeWithContentDescription(app.getString(R.string.home_folder_menu, "Essai renommé")).performClick()
        compose.onNodeWithText(app.getString(R.string.home_delete_folder)).performClick()
        compose.onNode(hasText(app.getString(R.string.home_delete_folder)) and hasClickAction()).performClick()
        compose.waitUntil(10_000) { model.folders.value.none { it.name == "Essai renommé" } }
        compose.waitUntil(10_000) {
            model.notes.value.any {
                it.id == "sunny-demo-folder-lifecycle" && it.folderName == null
            }
        }
        model.selectAllNotes()
        assertTrue(model.selectedNotes.value.contains("sunny-demo-pinned"))
        assertTrue(model.selectedNotes.value.contains("sunny-demo-folder-lifecycle"))
        assertTrue(model.selectedFolders.value.isEmpty())
    }

    @Test fun listModeAlsoShowsLocalMediaPreviews() {
        val prefs = app.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        val previousMode = prefs.getString(Constants.KEY_DISPLAY_MODE, Constants.DEFAULT_DISPLAY_MODE)
        try {
            prefs.edit().putString(Constants.KEY_DISPLAY_MODE, "list").apply()
            model.refreshDisplayMode()
            model.setSearchQuery("Mémo vocal")
            compose.waitUntil(10_000) { model.sortedNotesUnfoldered.value.size == 1 }
            compose.waitUntil(10_000) { compose.onAllNodesWithText("0:04").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription(app.getString(R.string.home_play_audio)).assertIsDisplayed()
            model.setSearchQuery("Souvenirs")
            compose.waitUntil(10_000) { model.sortedNotesUnfoldered.value.singleOrNull()?.title == "Souvenirs" }
            compose.onNodeWithContentDescription(app.getString(R.string.home_photo_preview)).assertIsDisplayed()
        } finally {
            prefs.edit().putString(Constants.KEY_DISPLAY_MODE, previousMode).apply()
            model.refreshDisplayMode()
        }
    }

    @Test fun folderOnlyHomeCanOpenFoldersAndAllNotes() {
        val prefs = app.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
        ThemePreferences.setFolderDrawer(prefs, false)
        model.refreshDisplayMode()
        compose.onNodeWithTag("home_folder_Personnel").assertIsDisplayed()
        compose.onNode(hasText("Courses") and !hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithContentDescription(app.getString(R.string.home_photo_preview)).assertDoesNotExist()
        screenshot("folder-home.png")
        compose.onNodeWithTag("home_folder_Personnel").performClick()
        compose.onNodeWithText("Souvenirs").assertIsDisplayed()
        compose.onNode(hasText("Courses") and !hasSetTextAction()).assertDoesNotExist()
        openFolders()
        compose.onNodeWithTag("home_folder_Personnel").assertIsDisplayed()
        compose.onNodeWithTag("home_folder_${app.getString(R.string.home_all_notes)}").performClick()
        compose.onNodeWithText("Courses").assertIsDisplayed()
        assertTrue(!ThemePreferences.getFolderDrawer(prefs))
        ThemePreferences.setFolderDrawer(prefs, true)
        model.refreshDisplayMode()
        compose.onNodeWithText("Courses").assertIsDisplayed()
    }

    @Test fun drawerOpensBySwipe() {
        compose.onRoot().performTouchInput {
            swipe(Offset(1f, height / 2f), Offset(width * 0.8f, height / 2f), 600)
        }
        compose.onNodeWithTag("folder_drawer").assertIsDisplayed()
        compose.onNodeWithTag("home_folder_Personnel").performClick()
        compose.onNodeWithText("Souvenirs").assertIsDisplayed()
        compose.onNode(hasText("Courses") and !hasSetTextAction()).assertDoesNotExist()
    }

    @Test fun cardDisplayOptionsActuallyChangeTheHome() {
        val settings = SettingsViewModel(app)
        settings.setShowNoteTimestamp(false)
        settings.setShowNoteTypeIcon(false)
        model.refreshNoteCardDisplaySettings()
        compose.onNodeWithTag("note_timestamp_sunny-demo-pinned", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("note_type_sunny-demo-pinned", useUnmergedTree = true).assertDoesNotExist()
        settings.setShowNoteTimestamp(true)
        settings.setShowNoteTypeIcon(true)
        model.refreshNoteCardDisplaySettings()
        compose.onNodeWithTag("note_timestamp_sunny-demo-pinned", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("note_type_sunny-demo-pinned", useUnmergedTree = true).assertIsDisplayed()
        settings.setNotePreviewLength(NotePreviewLength.TITLE_ONLY)
        model.refreshNotePreviewLength()
        compose.onNodeWithContentDescription(app.getString(R.string.home_photo_preview)).assertDoesNotExist()
        compose.onNodeWithContentDescription(app.getString(R.string.home_play_audio)).assertDoesNotExist()
        settings.setNotePreviewLength(NotePreviewLength.COMPACT)
        model.refreshNotePreviewLength()
        runBlocking {
            NotesStorage(app).saveNote(
                Note(
                    id = "settings-preview",
                    title = "Aperçu réglable",
                    content = "Ligne 1\nLigne 2\nLigne 3\nLigne 4\nLigne 5",
                    deviceId = "ui-test"
                )
            )
        }
        model.loadNotes(forceReload = true)
        model.setSearchQuery("Aperçu réglable")
        compose.waitUntil(10_000) { model.sortedNotesUnfoldered.value.singleOrNull()?.id == "settings-preview" }
        assertPreviewLines(NotePreviewLength.COMPACT.gridLargeLines)
        settings.setDisplayMode("list")
        model.refreshDisplayMode()
        assertPreviewLines(NotePreviewLength.COMPACT.listLines)
        settings.setCustomAppTitle("Mes essais")
        model.refreshCustomAppTitle()
        compose.onNodeWithText("Mes essais").assertIsDisplayed()
    }

    private fun assertPreviewLines(expected: Int) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag("note_preview_settings-preview", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(expected, layouts.single().layoutInput.maxLines)
    }

    private fun openFolders() {
        compose.onNodeWithContentDescription(app.getString(R.string.home_open_folders)).performClick()
        compose.waitForIdle()
    }

    private fun screenshot(name: String) {
        val node = if (name == "locked-drawer.png") {
            compose.onNodeWithText(app.getString(R.string.home_view_grid) + " ✓").assertDoesNotExist()
            compose.onNodeWithText(app.getString(R.string.home_view_list)).assertDoesNotExist()
            compose.onNodeWithTag("folder_drawer")
        } else {
            compose.onRoot()
        }
        node.captureToImage().asAndroidBitmap().let { image ->
            File(app.cacheDir, name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    /** Valid local media fixtures; never ships sample notes or media in the release APK. */
    private fun prepareMediaFixtures() {
        val directory = File(app.filesDir, "assets").apply { mkdirs() }
        val photo = File(directory, "sunny-demo.jpg")
        if (!photo.exists()) {
            val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.GREEN)
            photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            bitmap.recycle()
        }
        val audio = File(directory, "sunny-demo.wav")
        if (!audio.exists()) {
            val pcmBytes = 64_000
            val buffer = ByteBuffer.allocate(44 + pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
            buffer.put("RIFF".toByteArray()).putInt(36 + pcmBytes).put("WAVEfmt ".toByteArray()).putInt(16)
            buffer.putShort(1).putShort(1).putInt(8_000).putInt(16_000).putShort(2).putShort(16)
            buffer.put("data".toByteArray()).putInt(pcmBytes)
            audio.writeBytes(buffer.array())
        }
    }
}
