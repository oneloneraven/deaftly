package com.oneloneraven.deaftly

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.core.speech.CorrectingSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.FillerSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.PrimedSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import com.oneloneraven.deaftly.core.spelling.CasingSpeechRecogniser
import com.oneloneraven.deaftly.core.spelling.SpellingSpeechRecogniser
import com.oneloneraven.deaftly.core.template.TemplateRepository
import com.oneloneraven.deaftly.feedback.ENGAGE_SUBMISSIONS
import com.oneloneraven.deaftly.feedback.FeedbackKind
import com.oneloneraven.deaftly.feedback.FeedbackSender
import com.oneloneraven.deaftly.feedback.HttpFeedbackSender
import com.oneloneraven.deaftly.help.HelpRepository
import com.oneloneraven.deaftly.ocr.OcrOutcomes
import com.oneloneraven.deaftly.ocr.paddle.PaddleOcrNcnnRecogniser
import com.oneloneraven.deaftly.speech.Correction
import com.oneloneraven.deaftly.speech.Markers
import com.oneloneraven.deaftly.speech.MicrophoneAudioSource
import com.oneloneraven.deaftly.speech.SherpaConfig
import com.oneloneraven.deaftly.speech.SherpaSpeechRecogniser
import com.oneloneraven.deaftly.speech.loadCasing
import com.oneloneraven.deaftly.speech.loadSpelling
import com.oneloneraven.deaftly.speech.speechTrace
import com.oneloneraven.deaftly.speech.speechTuning
import com.oneloneraven.deaftly.storage.ChatCipher
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.storage.DataStoreSettingsRepository
import com.oneloneraven.deaftly.storage.DataStoreTemplateRepository
import com.oneloneraven.deaftly.storage.EncryptedOpenChatFiles
import com.oneloneraven.deaftly.storage.FileSavedChatStore
import com.oneloneraven.deaftly.storage.KeystoreChatCipher
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.storage.SavedChatStore
import com.oneloneraven.deaftly.storage.StorageNotices
import com.oneloneraven.deaftly.storage.createTemplateStore
import com.oneloneraven.deaftly.storage.refreshBuiltIns
import com.oneloneraven.deaftly.templates.builtInTemplates
import com.oneloneraven.deaftly.ui.chat.ChatOpening
import com.oneloneraven.deaftly.ui.chat.ChatViewModel
import com.oneloneraven.deaftly.ui.conversation.ChatInsertions
import com.oneloneraven.deaftly.ui.editor.EditorStrings
import com.oneloneraven.deaftly.ui.editor.EditorViewModel
import com.oneloneraven.deaftly.ui.facetoface.FaceToFaceViewModel
import com.oneloneraven.deaftly.ui.feedback.FeedbackViewModel
import com.oneloneraven.deaftly.ui.fill.FillViewModel
import com.oneloneraven.deaftly.ui.home.HomeViewModel
import com.oneloneraven.deaftly.ui.ocr.FrameImage
import com.oneloneraven.deaftly.ui.ocr.OcrViewModel
import com.oneloneraven.deaftly.ui.onboarding.SetupViewModel
import com.oneloneraven.deaftly.ui.savedchats.SavedChatsViewModel
import com.oneloneraven.deaftly.ui.settings.SettingsViewModel
import com.oneloneraven.deaftly.ui.settings.TranscribeSettingsViewModel
import com.oneloneraven.deaftly.ui.show.ShowViewModel
import com.oneloneraven.deaftly.ui.transcribe.TranscribeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.net.URL

class AppContainer(
    private val context: Context,
    private val chatCipher: ChatCipher = KeystoreChatCipher(),
) {
    val storageNotices = StorageNotices()

    private val store by lazy { createTemplateStore(context, builtInTemplates(context.resources), storageNotices) }

    val templateRepository: TemplateRepository by lazy {
        DataStoreTemplateRepository(store, { builtInTemplates(context.resources) }, storageNotices)
    }

    suspend fun refreshBuiltInTemplates() = store.refreshBuiltIns(builtInTemplates(context.resources))

    val settingsRepository: SettingsRepository by lazy { DataStoreSettingsRepository(store, storageNotices) }

    private val appScope = appScope()

    val savedChatStore: SavedChatStore by lazy { FileSavedChatStore(File(context.filesDir, "chats"), Dispatchers.IO, appScope) }

    val openChats by lazy { OpenChats(EncryptedOpenChatFiles(File(context.noBackupFilesDir, "open-chat"), chatCipher), appScope) }

    private val chatStores by lazy { ChatStores(savedChatStore, openChats, appScope) }

    fun startReadingChats() {
        openChats
        savedChatStore
    }

    val appVersion: String by lazy {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
    }

    private val feedbackSender: FeedbackSender by lazy { HttpFeedbackSender(URL(ENGAGE_SUBMISSIONS), appVersion) }

    fun feedbackViewModelFactory(
        kind: FeedbackKind,
        message: String,
    ) = viewModelFactory {
        initializer { FeedbackViewModel(kind, feedbackSender, createSavedStateHandle(), message) }
    }

    val helpRepository by lazy { HelpRepository(context.assets) }

    val ocrOutcomes = OcrOutcomes()
    val chatInsertions = ChatInsertions()

    val faceToFaceInsertions = ChatInsertions()

    fun ocrViewModelFactory(
        templateId: String,
        placeholderKey: String,
    ) = viewModelFactory {
        initializer {
            OcrViewModel(
                createRecogniser = { PaddleOcrNcnnRecogniser(context.applicationContext) },
                captureFrame = { frame, crop -> FrameImage.toBitmap(frame, crop).asImageBitmap() },
                loadFieldLabel = {
                    templateRepository.templates
                        .first()
                        .firstOrNull { it.id == templateId }
                        ?.placeholders
                        ?.get(placeholderKey)
                        ?.label
                },
            )
        }
    }

    val homeViewModelFactory =
        viewModelFactory {
            initializer { HomeViewModel(templateRepository, createSavedStateHandle()) }
        }

    fun editorViewModelFactory(templateId: String?) =
        viewModelFactory {
            initializer {
                val resources = context.resources
                val strings =
                    EditorStrings(copyTitle = { resources.getString(R.string.editor_copy_title, it) })
                EditorViewModel(templateId, templateRepository, createSavedStateHandle(), settingsRepository.personalNames, strings)
            }
        }

    val faceToFaceViewModelFactory =
        viewModelFactory {
            initializer { FaceToFaceViewModel(settingsRepository, openChats, faceToFaceInsertions) }
        }

    val transcribeViewModelFactory =
        viewModelFactory {
            initializer {
                TranscribeViewModel(
                    settingsRepository,
                    createSavedStateHandle(),
                    createSpeechRecogniser = ::speechRecogniser,
                    audio = microphone("transcribe"),
                    stores = chatStores,
                    markTranscript = ::mark,
                    trace = { event, details -> speechTrace.note("transcribe", event, recordings, details) },
                )
            }
        }

    val showViewModelFactory =
        viewModelFactory {
            initializer { ShowViewModel(settingsRepository) }
        }

    val settingsViewModelFactory =
        viewModelFactory {
            initializer { SettingsViewModel(settingsRepository, templateRepository) }
        }

    val transcribeSettingsViewModelFactory =
        viewModelFactory {
            initializer { TranscribeSettingsViewModel(settingsRepository) }
        }

    val savedChatsViewModelFactory =
        viewModelFactory {
            initializer { SavedChatsViewModel(savedChatStore, appScope) }
        }

    val setupViewModelFactory =
        viewModelFactory {
            initializer { SetupViewModel(settingsRepository, createSavedStateHandle()) }
        }

    fun chatViewModelFactory(opening: ChatOpening) =
        viewModelFactory {
            initializer {
                ChatViewModel(
                    settingsRepository,
                    createSavedStateHandle(),
                    opening,
                    chatInsertions,
                    chatStores,
                    createSpeechRecogniser = ::speechRecogniser,
                    audio = microphone("chat"),
                    markTranscript = ::mark,
                    trace = { event, details -> speechTrace.note("chat", event, recordings, details) },
                )
            }
        }

    private val speechTrace = speechTrace()

    private val markers by lazy { Markers(context.applicationContext, casing) }

    private val casing by lazy { loadCasing(context.applicationContext) }

    // Read on the speech worker, which can't suspend, so the level is kept current here.
    private val markingLevel by lazy {
        settingsRepository.transcribeSettings.map { it.markingLevel }.stateIn(appScope, SharingStarted.Eagerly, MarkingLevel.Default)
    }

    private val hideFillerWords by lazy {
        settingsRepository.transcribeSettings.map { it.hideFillerWords }.stateIn(appScope, SharingStarted.Eagerly, true)
    }

    private fun speechRecogniser(): SpeechRecogniser {
        appScope.launch(Dispatchers.Default) { markers.prepare() }
        val spelling = loadSpelling(context.applicationContext)
        val tuning = speechTuning(context.applicationContext)
        val engine = SherpaSpeechRecogniser(context.applicationContext, SherpaConfig(trailingSilenceSeconds = tuning.pauseSeconds))
        appScope.launch(Dispatchers.Default) { correction.prepare() }
        // Corrected before fillers are hidden, as the correction model was trained on text that kept them.
        val spelled = SpellingSpeechRecogniser(speechTrace.raw(PrimedSpeechRecogniser(engine, tuning.primingSeconds)), spelling)
        val filtered = FillerSpeechRecogniser(CorrectingSpeechRecogniser(spelled, correction::correct)) { hideFillerWords.value }
        return speechTrace.cleaned(CasingSpeechRecogniser(filtered, casing))
    }

    private val correction by lazy { Correction(context.applicationContext, markers) }

    private fun microphone(screen: String) = speechTrace.audio(MicrophoneAudioSource(Dispatchers.IO), screen, recordings)

    private val recordings = { File(checkNotNull(context.getExternalFilesDir(null)), "recordings") }

    private fun mark(utterance: SpeechEvent.Utterance): List<WordMark> {
        val level = markingLevel.value
        speechTrace.marked(utterance, level) { markers.mark(utterance, it) }
        return markers.mark(utterance, level)
    }

    fun fillViewModelFactory(templateId: String) =
        viewModelFactory {
            initializer { FillViewModel(templateId, templateRepository, settingsRepository, createSavedStateHandle(), ocrOutcomes) }
        }
}
