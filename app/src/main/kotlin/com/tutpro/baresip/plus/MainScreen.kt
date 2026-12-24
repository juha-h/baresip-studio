package com.tutpro.baresip.plus

import android.Manifest.permission.ACCESS_LOCAL_NETWORK
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.POST_NOTIFICATIONS
import android.Manifest.permission.READ_EXTERNAL_STORAGE
import android.Manifest.permission.RECORD_AUDIO
import android.Manifest.permission.WRITE_EXTERNAL_STORAGE
import android.app.Activity
import android.app.Activity.RESULT_OK
import android.app.KeyguardManager
import android.content.Context
import android.content.Context.AUDIO_SERVICE
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioManager
import android.media.MediaActionSound
import android.net.Uri
import android.os.Build.VERSION
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.telecom.TelecomManager
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SpeakerPhone
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material.icons.filled.VideoCameraFront
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material.icons.outlined.ArrowCircleRight
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import coil.compose.AsyncImage
import com.tutpro.baresip.plus.BaresipService.Companion.circleGreen
import com.tutpro.baresip.plus.BaresipService.Companion.colorblind
import com.tutpro.baresip.plus.BaresipService.Companion.uas
import com.tutpro.baresip.plus.BaresipService.Companion.uasStatus
import com.tutpro.baresip.plus.CustomElements.AlertDialog
import com.tutpro.baresip.plus.CustomElements.DropdownMenu
import com.tutpro.baresip.plus.CustomElements.PasswordDialog
import com.tutpro.baresip.plus.CustomElements.SelectableAlertDialog
import com.tutpro.baresip.plus.CustomElements.verticalScrollbar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private val showVideoLayout = mutableStateOf(false)

private val dialpadButtonEnabled = mutableStateOf(true)
private var pullToRefreshEnabled = mutableStateOf(true)

private var downloadsInputUri: Uri? = null
private var downloadsOutputUri: Uri? = null

private val alertTitle = mutableStateOf("")
private val alertMessage = mutableStateOf("")
private val showAlert = mutableStateOf(false)

private val dialogTitle = mutableStateOf("")
private val dialogMessage = mutableStateOf("")
private val firstText = mutableStateOf("")
private val onFirstClicked = mutableStateOf({})
private val secondText = mutableStateOf("")
private val onSecondClicked = mutableStateOf({})
private val lastText = mutableStateOf("")
private val onLastClicked = mutableStateOf({})
private val showDialog = mutableStateOf(false)

private val passwordTitle = mutableStateOf("")
private val showPasswordDialog = mutableStateOf(false)
private val showPasswordsDialog = mutableStateOf(false)

private var passwordAccounts = mutableListOf<String>()
private var password = mutableStateOf("")

private val selectItems = CustomElements.selectItems
private val selectItemAction = CustomElements.selectItemAction
private val showSelectItemDialog = CustomElements.showSelectItemDialog

private fun checkLockedAndToast(ctx: Context): Boolean {
    val kgm = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    if (kgm.isKeyguardLocked) {
        Toast.makeText(ctx, ctx.getString(R.string.unlock_to_access_full_app), Toast.LENGTH_LONG).show()
        (ctx as? Activity)?.let { Utils.requestDismissKeyguard(it) }
        return true
    }
    return false
}

fun NavGraphBuilder.mainScreenRoute(
    navController: NavController,
    viewModel: ViewModel,
    onRequestPermissions: () -> Unit,
    onRestartApp: () -> Unit,
    onQuitApp: () -> Unit
) {
    composable("main") {
        MainScreen(
            navController = navController,
            viewModel = viewModel,
            onRequestPermissions = onRequestPermissions,
            onRestartClick = onRestartApp,
            onQuitClick = onQuitApp
        )
    }
}

@Composable
private fun MainScreen(
    navController: NavController,
    viewModel: ViewModel,
    onRequestPermissions: () -> Unit,
    onRestartClick: () -> Unit,
    onQuitClick: () -> Unit
) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyboardController = LocalSoftwareKeyboardController.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    Log.d(TAG, "Resumed to MainScreen")
                    BaresipService.isMainVisible = true
                    viewModel.updateSpeakerPhoneStatus(BaresipService.speakerPhone)
                    viewModel.updateCalls(Call.calls().toList())

                    if (Call.inCall())
                        (ctx as? Activity)?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    else
                        (ctx as? Activity)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

                    viewModel.resetUIRendered()

                    (Call.call("incoming") ?: Call.calls().lastOrNull())?.let {
                        spinToAor(viewModel, it.ua.account.aor, it, force = true)
                    } ?: run {
                        if (uas.value.isNotEmpty() && viewModel.selectedAor.value == "")
                            spinToAor(viewModel, uas.value.first().account.aor, force = true)
                        else
                            viewModel.triggerAccountUpdate()
                    }
                }

                Lifecycle.Event.ON_PAUSE -> {
                    Log.d(TAG, "Paused from MainScreen")
                    BaresipService.isMainVisible = false
                }

                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            Log.d(TAG, "onDispose for MainScreen")
            lifecycleOwner.lifecycle.removeObserver(observer)
            BaresipService.isMainVisible = false
        }
    }

    if (showAlert.value)
        AlertDialog(
            showDialog = showAlert,
            title = alertTitle.value,
            message = alertMessage.value,
            lastButtonText = stringResource(R.string.ok),
        )

    if (showDialog.value)
        AlertDialog(
            showDialog = showDialog,
            title = stringResource(R.string.confirmation),
            message = dialogMessage.value,
            firstButtonText = firstText.value,
            onFirstClicked = onFirstClicked.value,
            secondButtonText = secondText.value,
            onSecondClicked = onSecondClicked.value,
            lastButtonText = lastText.value,
            onLastClicked = onLastClicked.value,
        )

    if (showPasswordDialog.value) {
        val encryptPasswordTitle = stringResource(R.string.encrypt_password)
        PasswordDialog(
            ctx = ctx,
            showPasswordDialog = showPasswordDialog,
            password = password,
            emptyOk = true,
            keyboardController = keyboardController,
            title = passwordTitle.value,
            okAction = {
                if (passwordTitle.value == encryptPasswordTitle)
                    backup(ctx, password.value)
                else
                    restore(ctx, password.value, onRestartClick)
                password.value = ""
            },
            cancelAction = {
                if (downloadsOutputUri != null)
                    Utils.deleteFile(ctx, downloadsOutputUri!!)
            }
        )
    }

    if (showPasswordsDialog.value) {
        if (passwordAccounts.isNotEmpty()) {
            val account = passwordAccounts.removeAt(0)
            val params = account.substringAfter(">")
            if (Utils.paramValue(params, "auth_user") != "" &&
                Utils.paramValue(params, "auth_pass") == ""
            ) {
                val aor = account.substringAfter("<").substringBefore(">")
                PasswordDialog(
                    ctx = ctx,
                    showPasswordDialog = showPasswordsDialog,
                    password = password,
                    keyboardController = keyboardController,
                    title = stringResource(R.string.authentication_password),
                    message = stringResource(R.string.account) + " " + Utils.plainAor(aor),
                    okAction = {
                        if (password.value != "")
                            BaresipService.aorPasswords[aor] = password.value
                        showPasswordsDialog.value = true
                    },
                    cancelAction = { showPasswordsDialog.value = true }
                )
            }
            else {
                showPasswordsDialog.value = false
                showPasswordsDialog.value = true
            }
        }
        else
            onRequestPermissions()
    }

    LaunchedEffect(Unit) {
        val permissions = if (VERSION.SDK_INT >= 37)
            arrayOf(POST_NOTIFICATIONS, RECORD_AUDIO, BLUETOOTH_CONNECT, ACCESS_LOCAL_NETWORK)
        else if (VERSION.SDK_INT >= 33)
            arrayOf(POST_NOTIFICATIONS, RECORD_AUDIO, BLUETOOTH_CONNECT)
        else if (VERSION.SDK_INT >= 31)
            arrayOf(RECORD_AUDIO, BLUETOOTH_CONNECT)
        else if (VERSION.SDK_INT < 29)
            arrayOf(RECORD_AUDIO, READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE)
        else
            arrayOf(RECORD_AUDIO)

        if (!BaresipService.isServiceRunning || !Utils.checkPermissions(ctx, permissions)) {
            val path = ctx.filesDir.absolutePath + "/accounts"
            val fileBytes = if (File(path).exists()) Utils.getFileContents(path) else null
            if (fileBytes != null) {
                passwordAccounts = String(
                    fileBytes,
                    Charsets.UTF_8
                ).lines().toMutableList()
                showPasswordsDialog.value = true
            }
            else
                // Baresip is started for the first time or permissions are missing
                onRequestPermissions()
        }
    }

    if (showVideoLayout.value)
        VideoLayout(ctx = ctx, viewModel= viewModel,
            onCloseVideo = {
                showVideoLayout.value = false
            }
        )
    else
        DefaultLayout(ctx, navController, viewModel, onRestartClick, onQuitClick)
}

@Composable
fun DefaultLayout(ctx: Context, navController: NavController, viewModel: ViewModel,
                  onRestartClick: () -> Unit, onQuitClick: () -> Unit) {

    val keyboardController = LocalSoftwareKeyboardController.current

    val showKeyboard by viewModel.showKeyboard.collectAsState()
    val hideKeyboard by viewModel.hideKeyboard.collectAsState()

    LaunchedEffect(showKeyboard) {
        if (showKeyboard > 0) keyboardController?.show()
    }

    LaunchedEffect(hideKeyboard) {
        if (hideKeyboard > 0) keyboardController?.hide()
    }

    val configuration = LocalConfiguration.current
    val selectedAor by viewModel.selectedAor.collectAsState()
    val ua = uas.value.find { it.account.aor == selectedAor }
    val call = ua?.currentCall()

    LaunchedEffect(key1 = call?.status, key2 = configuration.orientation) {
        val isConnected = call != null && call.status.value == "connected" && !call.held
        if (isConnected && configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
            keyboardController?.hide()
    }

    val encryptPasswordTitle = stringResource(R.string.encrypt_password)
    val backupRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.also { uri ->
                downloadsOutputUri = uri
                passwordTitle.value = encryptPasswordTitle
                showPasswordDialog.value = true
            }
        }
    }

    val noticeTitle = stringResource(R.string.notice)
    val noBackupMessage = stringResource(R.string.no_backup)
    fun launchBackupRequest() {
        if (VERSION.SDK_INT < 29) {
            if (!Utils.checkPermissions(ctx, arrayOf(WRITE_EXTERNAL_STORAGE))) {
                alertTitle.value = noticeTitle
                alertMessage.value = noBackupMessage
                showAlert.value = true
            }
            else {
                val path = Utils.downloadsPath("baresip+.bs")
                downloadsOutputUri = File(path).toUri()
                passwordTitle.value = encryptPasswordTitle
                showPasswordDialog.value = true
            }
        }
        else {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/octet-stream"
                putExtra(
                    Intent.EXTRA_TITLE,
                    "baresip+_" + SimpleDateFormat(
                        "yyyy_MM_dd_HH_mm_ss",
                        Locale.getDefault()
                    ).format(Date())
                )
                putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                )
            }
            backupRequestLauncher.launch(intent)
        }
    }

    val decryptPasswordTitle = stringResource(R.string.decrypt_password)
    val restoreRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            result.data?.data?.also { uri ->
                downloadsInputUri = uri
                passwordTitle.value = decryptPasswordTitle
                showPasswordDialog.value = true
            }
        }
    }

    val noRestoreMessage = stringResource(R.string.no_restore)
    fun launchRestoreRequest() {
        if (VERSION.SDK_INT < 29) {
            if (!Utils.checkPermissions(ctx, arrayOf(READ_EXTERNAL_STORAGE))) {
                alertTitle.value = noticeTitle
                alertMessage.value = noRestoreMessage
                showAlert.value = true
            }
            else {
                val path = Utils.downloadsPath("baresip+.bs")
                downloadsInputUri = File(path).toUri()
                passwordTitle.value = decryptPasswordTitle
                showPasswordDialog.value = true
            }
        }
        else {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/octet-stream"
                putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                )
            }
            restoreRequestLauncher.launch(intent)
        }
    }

    val logcatRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK)
            result.data?.data?.also { uri ->
                try {
                    val out = ctx.contentResolver.openOutputStream(uri)
                    val process = Runtime.getRuntime().exec("logcat -d --pid=${Process.myPid()}")
                    val bufferedReader = process.inputStream.bufferedReader()
                    bufferedReader.forEachLine { line ->
                        out!!.write(line.toByteArray())
                        out.write('\n'.code.toByte().toInt())
                    }
                    out!!.close()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to write logcat to file: $e")
                }
            }
    }

    fun launchLogcatRequest() {
        if (VERSION.SDK_INT >= 29) {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TITLE,
                    "baresip+_logcat_" + SimpleDateFormat(
                        "yyyy_MM_dd_HH_mm_ss",
                        Locale.getDefault()
                    ).format(Date())
                )
                putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                )
            }
            logcatRequestLauncher.launch(intent)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                viewModel = viewModel,
                navController = navController,
                onBackupClick = { launchBackupRequest() },
                onRestoreClick = { launchRestoreRequest() },
                onLogcatClick = { launchLogcatRequest() },
                onRestartClick = onRestartClick,
                onQuitClick = onQuitClick
            )
        },
        bottomBar = { BottomBar(ctx, viewModel, navController) },
        content = { contentPadding -> MainContent(navController, viewModel, contentPadding) }
    )
}

@Composable
private fun TopAppBar(
    viewModel: ViewModel,
    navController: NavController,
    onBackupClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onLogcatClick: () -> Unit,
    onRestartClick: () -> Unit,
    onQuitClick: () -> Unit
) {
    val ctx = LocalContext.current
    val currentMicIcon by viewModel.micIcon.collectAsState()

    val recOffImage = Icons.Filled.VoiceOverOff
    val recOnImage = Icons.Filled.RecordVoiceOver
    var isRecOn by remember { mutableStateOf(BaresipService.isRecOn) }
    val isSpeakerOn by viewModel.isSpeakerOn.collectAsState()
    var menuExpanded by remember { mutableStateOf(false) }

    val about = stringResource(R.string.about)
    val settings = stringResource(R.string.configuration)
    val accounts = stringResource(R.string.accounts)
    val backup = stringResource(R.string.backup)
    val restore = stringResource(R.string.restore)
    val logcat = stringResource(R.string.logcat)
    val restart = stringResource(R.string.restart)
    val quit = stringResource(R.string.quit)

    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.baresip) + "+",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            titleContentColor = MaterialTheme.colorScheme.primary,
            navigationIconContentColor = MaterialTheme.colorScheme.secondary,
            actionIconContentColor = MaterialTheme.colorScheme.secondary
        ),
        actions = {

            val selectedAor by viewModel.selectedAor.collectAsState()
            val uas by uas
            val isMobile = uas.find { it.account.aor == selectedAor }?.account?.isMobile ?: false

            if (!isMobile) {
                Spacer(modifier = Modifier.width(8.dp))

                val callRecordingTitle = stringResource(R.string.call_recording_title)
                val callRecordingMessage = stringResource(R.string.call_recording_tip)
                Box(contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = {
                                if (checkLockedAndToast(ctx)) return@combinedClickable
                                if (Call.call("connected") == null) {
                                    BaresipService.isRecOn = !BaresipService.isRecOn
                                    if (BaresipService.isRecOn)
                                        Api.module_load("sndfile")
                                    else
                                        Api.module_unload("sndfile")
                                    isRecOn = BaresipService.isRecOn
                                }
                                else
                                    Toast.makeText(
                                        ctx,
                                        R.string.rec_in_call,
                                        Toast.LENGTH_SHORT
                                    ).show()
                            },
                            onLongClick = {
                                alertTitle.value = callRecordingTitle
                                alertMessage.value = callRecordingMessage
                                showAlert.value = true
                            }
                        )
                ) {
                    Icon(
                        imageVector = if (isRecOn) recOnImage else recOffImage,
                        contentDescription = null,
                        tint = if (isRecOn)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(22.dp))

            val microPhoneTitle = stringResource(R.string.microphone_title)
            val microPhoneMessage = stringResource(R.string.microphone_tip)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = {
                            if (Call.call("connected") != null) {
                                val newMuteState = !BaresipService.isMicMuted
                                BaresipService.setMicMute(newMuteState)
                                if (newMuteState)
                                    viewModel.updateMicIcon(Icons.Filled.MicOff)
                                else
                                    viewModel.updateMicIcon(Icons.Filled.Mic)
                            }
                        },
                        onLongClick = {
                            alertTitle.value = microPhoneTitle
                            alertMessage.value = microPhoneMessage
                            showAlert.value = true
                        }
                    )
            ) {
                Icon(
                    imageVector = currentMicIcon,
                    contentDescription = null,
                    tint = if (BaresipService.isMicMuted)
                        MaterialTheme.colorScheme.error
                    else
                        MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            val speakerPhoneTitle = stringResource(R.string.speakerphone_title)
            val speakerPhoneMessage = stringResource(R.string.speakerphone_tip)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = { BaresipService.instance?.toggleSpeakerphone() },
                        onLongClick = {
                            alertTitle.value = speakerPhoneTitle
                            alertMessage.value = speakerPhoneMessage
                            showAlert.value = true
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Filled.SpeakerPhone,
                    contentDescription = null,
                    tint = if (isSpeakerOn)
                        MaterialTheme.colorScheme.error
                    else
                        MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(40.dp)
                )
            }

            IconButton(
                onClick = { menuExpanded = !menuExpanded }
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Menu",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                menuItems = listOfNotNull(
                    MenuItem(about, Icons.Outlined.Info),
                    MenuItem(settings, Icons.Outlined.Settings),
                    MenuItem(accounts, Icons.Outlined.ManageAccounts),
                    MenuItem(backup, Icons.Outlined.Upload),
                    MenuItem(restore, Icons.Outlined.Download),
                    if (VERSION.SDK_INT >= 29) MenuItem(logcat, Icons.AutoMirrored.Outlined.ReceiptLong) else null,
                    MenuItem(restart, Icons.Outlined.RestartAlt),
                    MenuItem(quit, Icons.AutoMirrored.Filled.Logout)
                ),
                onItemClick = { selectedItem ->
                    menuExpanded = false
                    if (checkLockedAndToast(ctx)) return@DropdownMenu
                    when (selectedItem) {
                        about -> { navController.navigate("about") }
                        settings -> { navController.navigate("settings") }
                        accounts -> { navController.navigate("accounts") }
                        backup -> onBackupClick()
                        restore -> onRestoreClick()
                        logcat -> onLogcatClick()
                        restart -> onRestartClick()
                        quit -> onQuitClick()
                    }
                }
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DockedToolbarItem(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    iconSize: Dp = 36.dp
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(contentDescription) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                tint = tint
            )
        }
    }
}

@Composable
private fun BottomBar(ctx: Context, viewModel: ViewModel, navController: NavController) {

    val aor by viewModel.selectedAor.collectAsState()
    val accountUpdate by viewModel.accountUpdate.collectAsState()

    val showVmIcon = remember(aor, accountUpdate) {
        aor.isNotEmpty() && (Account.ofAor(aor)?.vmUri?.isNotEmpty() == true)
    }
    val hasNewVoicemail = remember(aor, accountUpdate) {
        aor.isNotEmpty() && ((Account.ofAor(aor)?.vmNew ?: 0) > 0)
    }
    val isMobile = remember(aor, accountUpdate) {
        aor.isNotEmpty() && (Account.ofAor(aor)?.isMobile == true)
    }
    val hasUnreadMessages = remember(aor, accountUpdate) {
        aor.isNotEmpty() && (Account.ofAor(aor)?.unreadMessages == true)
    }
    val hasMissedCalls = remember(aor, accountUpdate) {
        aor.isNotEmpty() && (Account.ofAor(aor)?.missedCalls == true)
    }

    val isDialpadVisible by viewModel.isDialpadVisible.collectAsState()

    val voicemailLabel = stringResource(R.string.voicemail_uri)
    val contactsLabel = stringResource(R.string.contacts)
    val chatsLabel = stringResource(R.string.chats)
    val historyLabel = stringResource(R.string.call_history)
    val dialpadLabel = stringResource(R.string.numeric_keypad)

    val iconSize = 36.dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = if (showVmIcon) 16.dp else 32.dp, end = if (showVmIcon) 16.dp else 32.dp, bottom = 12.dp)
            .shadow(12.dp, RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(32.dp))
            .height(64.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showVmIcon)
                DockedToolbarItem(
                    enabled = aor.isNotEmpty(),
                    onClick = {
                        if (checkLockedAndToast(ctx)) return@DockedToolbarItem
                        val ua = UserAgent.ofAor(aor) ?: return@DockedToolbarItem
                        val acc = ua.account
                        if (acc.vmUri.isNotEmpty()) {
                            if (isMobile) {
                                val intent = Intent(ctx, MainActivity::class.java)
                                intent.putExtra("uap", ua.uap)
                                intent.putExtra("peer", acc.vmUri)
                                handleIntent(ctx, viewModel, intent, "call")
                            }
                            else {
                                dialogTitle.value = ctx.getString(R.string.voicemail_messages)
                                dialogMessage.value = acc.vmMessages(ctx)
                                firstText.value = ctx.getString(R.string.cancel)
                                onFirstClicked.value = {}
                                secondText.value = ""
                                lastText.value = ctx.getString(R.string.listen)
                                onLastClicked.value = {
                                    val intent = Intent(ctx, MainActivity::class.java)
                                    intent.putExtra("uap", ua.uap)
                                    intent.putExtra("peer", acc.vmUri)
                                    handleIntent(ctx, viewModel, intent, "call")
                                }
                                showDialog.value = true
                            }
                        }
                    },
                    icon = Icons.Filled.Voicemail,
                    contentDescription = voicemailLabel,
                    iconSize = iconSize,
                    tint = if (hasNewVoicemail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                )

            DockedToolbarItem(
                onClick = {
                    if (checkLockedAndToast(ctx)) return@DockedToolbarItem
                    navController.navigate("contacts")
                },
                icon = Icons.Filled.Person,
                contentDescription = contactsLabel,
                iconSize = iconSize,
                tint = MaterialTheme.colorScheme.secondary
            )

            DockedToolbarItem(
                enabled = aor.isNotEmpty(),
                onClick = {
                    if (checkLockedAndToast(ctx)) return@DockedToolbarItem
                    navController.navigate("chats/$aor")
                },
                icon = Icons.AutoMirrored.Filled.Chat,
                contentDescription = chatsLabel,
                iconSize = iconSize,
                tint = if (hasUnreadMessages) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            )

            DockedToolbarItem(
                enabled = aor.isNotEmpty(),
                onClick = {
                    if (checkLockedAndToast(ctx)) return@DockedToolbarItem
                    navController.navigate("calls/$aor")
                },
                icon = Icons.Filled.History,
                contentDescription = historyLabel,
                iconSize = iconSize,
                tint = if (hasMissedCalls) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            )

            DockedToolbarItem(
                onClick = {
                    if (checkLockedAndToast(ctx)) return@DockedToolbarItem
                    viewModel.toggleDialpadVisibility()
                },
                enabled = dialpadButtonEnabled.value,
                icon = Icons.Filled.Dialpad,
                contentDescription = dialpadLabel,
                iconSize = iconSize,
                tint = if (isDialpadVisible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
            )
        }
    }
}

enum class Video { NONE, ON, PENDING, OFF }

@Composable
private fun OutgoingCallCard(
    ctx: Context,
    call: Call
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.outgoing_call_to_dots).replace("…", "").trim(),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )

        val peerUri = call.peerUri
        val contact = Contact.findContact(peerUri)
        val avatarSize = 120.dp

        when (contact) {
            is Contact.BaresipContact -> {
                val avatarImage = contact.avatarImage
                if (avatarImage != null)
                    CustomElements.ImageAvatar(avatarImage, size = avatarSize)
                else
                    CustomElements.TextAvatar(contact.name, contact.color, size = avatarSize)
            }
            is Contact.AndroidContact -> {
                val thumbNailUri = contact.thumbnailUri
                if (thumbNailUri != null)
                    AsyncImage(
                        model = thumbNailUri,
                        contentDescription = "Avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(avatarSize).clip(CircleShape)
                    )
                else
                    CustomElements.TextAvatar(contact.name, contact.color, size = avatarSize)
            }
            null -> {
                CustomElements.TextAvatar(
                    name = Utils.friendlyUri(ctx, peerUri, call.ua.account),
                    color = 0xFFCCCCCC.toInt(),
                    size = avatarSize
                )
            }
        }

        Text(
            text = call.callUri.value,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.9f),
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (call.terminated.value) return@IconButton
                    call.terminated.value = true
                    Log.d(TAG, "AoR ${call.ua.account.aor} canceling call ${call.callp}")
                    call.hangup(487, "Request Terminated")
                },
                modifier = Modifier
                    .size(64.dp)
                    .background(colorResource(R.color.colorTrafficRed), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
private fun IncomingCallCard(
    ctx: Context,
    call: Call
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.incoming_call_from_dots).replace("…", "").trim(),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )

        val peerUri = call.peerUri
        val contact = Contact.findContact(peerUri)
        val avatarSize = 120.dp

        when (contact) {
            is Contact.BaresipContact -> {
                val avatarImage = contact.avatarImage
                if (avatarImage != null)
                    CustomElements.ImageAvatar(avatarImage, size = avatarSize)
                else
                    CustomElements.TextAvatar(contact.name, contact.color, size = avatarSize)
            }
            is Contact.AndroidContact -> {
                val thumbNailUri = contact.thumbnailUri
                if (thumbNailUri != null)
                    AsyncImage(
                        model = thumbNailUri,
                        contentDescription = "Avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(avatarSize).clip(CircleShape)
                    )
                else
                    CustomElements.TextAvatar(contact.name, contact.color, size = avatarSize)
            }
            null -> {
                CustomElements.TextAvatar(
                    name = Utils.friendlyUri(ctx, peerUri, call.ua.account),
                    color = 0xFFCCCCCC.toInt(),
                    size = avatarSize
                )
            }
        }

        Text(
            text = call.callUri.value,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.9f),
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { answer(ctx, call, false) },
                modifier = Modifier
                    .size(64.dp)
                    .background(colorResource(R.color.colorTrafficGreen), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
            if (call.hasVideo()) {
                Spacer(Modifier.width(48.dp))
                IconButton(
                    onClick = { answer(ctx, call, true) },
                    modifier = Modifier
                        .size(64.dp)
                        .background(colorResource(R.color.colorTrafficGreen), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.VideoCall,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            Spacer(Modifier.width(48.dp))
            IconButton(
                onClick = { reject(call) },
                modifier = Modifier
                    .size(64.dp)
                    .background(colorResource(R.color.colorTrafficRed), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
private fun CallCard(
    ctx: Context,
    viewModel: ViewModel,
    call: Call?,
    dialerState: ViewModel.DialerState?
) {
    if (call != null) {
        if (call.status.value == "incoming") {
            IncomingCallCard(ctx, call)
            return
        }
        if ((call.status.value == "outgoing" || call.status.value == "transferring") && !call.conferenceCall) {
            OutgoingCallCard(ctx, call)
            return
        }
    }
    Column {
            CallUriRow(ctx, viewModel, call, dialerState)
            CallRow(ctx, viewModel, call, dialerState)
            if (call != null && call.showHangupButton.value && !call.conferenceCall) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (call.terminated.value) return@IconButton
                            call.terminated.value = true
                            Log.d(TAG, "AoR ${call.ua.account.aor} hanging up call ${call.callp}")
                            call.hangup(487, "Request Terminated")
                        },
                        modifier = Modifier
                            .size(64.dp)
                            .background(colorResource(R.color.colorTrafficRed), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }
            if (call != null && call.showOnHoldNotice.value) OnHoldNotice()
        }
}

@Composable
private fun MainContent(navController: NavController, viewModel: ViewModel, contentPadding: PaddingValues) {

    var isRefreshing by remember { mutableStateOf(false) }
    val refreshState = rememberPullToRefreshState()
    var offset by remember { mutableFloatStateOf(0f) }
    val swipeThreshold = 200
    val ctx = LocalContext.current

    val calls by viewModel.calls.collectAsState()
    val selectedAor by viewModel.selectedAor.collectAsState()
    val ua = uas.value.find { it.account.aor == selectedAor }
    val aorCalls = calls.filter { it.ua.account.aor == selectedAor }
    val hasActiveCalls = aorCalls.any { !it.callOnHold.value }
    val conferenceCall = aorCalls.any { it.conferenceCall }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(1000.milliseconds)
            isRefreshing = false
        }
    }

    SelectableAlertDialog(
        openDialog = showSelectItemDialog,
        title = stringResource(R.string.choose_destination_uri),
        items = selectItems.value,
        onItemClicked = selectItemAction.value,
        neutralButtonText = stringResource(R.string.cancel),
        onNeutralClicked = {}
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(contentPadding)
            .padding(top = 18.dp, bottom = 6.dp, start = 16.dp, end = 16.dp)
            .fillMaxSize()
            .pullToRefresh(
                state = refreshState,
                isRefreshing = isRefreshing,
                onRefresh = {
                    isRefreshing = true
                    if (uas.value.isNotEmpty()) {
                        if (viewModel.selectedAor.value == "")
                            spinToAor(viewModel, uas.value.first().account.aor)
                        val ua = UserAgent.ofAor(viewModel.selectedAor.value)
                        if (ua != null && ua.account.regint > 0)
                            Api.ua_register(ua.uap)
                    }
                },
                enabled = pullToRefreshEnabled.value,
            )
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset = 0f },
                    onDragEnd = {
                        if (checkLockedAndToast(ctx)) {
                            offset = 0f
                            return@detectHorizontalDragGestures
                        }
                        if (offset < -swipeThreshold) {
                            if (uas.value.isNotEmpty()) {
                                val curPos = UserAgent.findAorIndex(viewModel.selectedAor.value)
                                val newPos = if (curPos == null)
                                    0
                                else
                                    (curPos + 1) % uas.value.size
                                if (curPos != newPos) {
                                    val ua = uas.value[newPos]
                                    spinToAor(viewModel, ua.account.aor)
                                    showCall(ctx, viewModel, ua)
                                }
                            }
                        }
                        else if (offset > swipeThreshold && uas.value.isNotEmpty()) {
                            val curPos = UserAgent.findAorIndex(viewModel.selectedAor.value)
                            val newPos = when (curPos) {
                                null -> 0
                                0 -> uas.value.size - 1
                                else -> curPos - 1
                            }
                            if (curPos != newPos) {
                                val ua = uas.value[newPos]
                                spinToAor(viewModel, ua.account.aor)
                                showCall(ctx, viewModel, ua)
                            }
                        }
                    }
                ) { _, dragAmount -> offset += dragAmount }
            }
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AccountSpinner(ctx, viewModel, navController)

        aorCalls.forEach { call ->
            key(call.callp) {
                CallCard(ctx = ctx, viewModel = viewModel, call = call, dialerState = null)
            }
        }

        val showEmptyCard = if (ua?.account?.isMobile == true)
            aorCalls.isEmpty()
        else
            !hasActiveCalls || conferenceCall

        if (showEmptyCard)
            CallCard(ctx = ctx, viewModel = viewModel, call = null, dialerState = viewModel.dialerState)

        Indicator(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            isRefreshing = isRefreshing,
            state = refreshState,
        )
    }
}

@Composable
private fun AccountSpinner(ctx: Context, viewModel: ViewModel, navController: NavController) {

    var expanded by rememberSaveable { mutableStateOf(false) }
    val selected: String by viewModel.selectedAor.collectAsState()
    val accountUpdate by viewModel.accountUpdate.collectAsState()
    val uasValue by uas

    LaunchedEffect(uasValue, selected, accountUpdate) {
        val selected = viewModel.selectedAor.value
        if (uas.value.isEmpty()) {
            if (selected != "") viewModel.updateSelectedAor("")
        }
        else if (selected == "" || UserAgent.ofAor(selected) == null) {
            viewModel.updateSelectedAor(uas.value.first().account.aor)
        }
        val ua = UserAgent.ofAor(viewModel.selectedAor.value)
        if (ua != null) {
            val callToShow = if (viewModel.focusedCall.value?.ua?.account?.aor == ua.account.aor)
                viewModel.focusedCall.value
            else
                ua.currentCall()
            showCall(ctx, viewModel, ua, callToShow)
        }
    }

    if (selected == "") {
        OutlinedButton(
            onClick = {
                if (checkLockedAndToast(ctx)) return@OutlinedButton
                navController.navigate("accounts")
            },
            modifier = Modifier.padding(horizontal = 4.dp).height(50.dp).fillMaxWidth(),
            colors = ButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) { Text(text = "") }
    }
    else
        OutlinedButton(
            onClick = {
                if (checkLockedAndToast(ctx)) return@OutlinedButton
                expanded = !expanded
            },
            enabled = true,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .height(50.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            if (!checkLockedAndToast(ctx))
                                expanded = true
                        },
                        onLongPress = {
                            val ua = UserAgent.ofAor(selected)
                            if (ua != null) {
                                val acc = ua.account
                                if (!acc.isMobile) {
                                    if (Api.account_regint(acc.accp) > 0) {
                                        Api.account_set_regint(acc.accp, 0)
                                        Api.ua_unregister(ua.uap)
                                    }
                                    else {
                                        Api.account_set_regint(acc.accp, acc.configuredRegInt)
                                        Api.ua_register(ua.uap)
                                    }
                                    acc.regint = Api.account_regint(acc.accp)
                                    Account.saveAccounts()
                                }
                            }
                        }
                    )
                },
            colors = ButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(
                    uasStatus.value[selected] ?: R.drawable.circle_yellow
                ),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .clickable(onClick = {
                        if (checkLockedAndToast(ctx)) return@clickable
                        navController.navigate("account/$selected/old")
                    })
            )
            Text(
                text = Account.ofAor(selected)?.text() ?: "",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(
                        onClick = {
                            if (!checkLockedAndToast(ctx))
                                expanded = true
                        },
                        onLongClick = {
                            val ua = UserAgent.ofAor(selected)
                            if (ua != null) {
                                val acc = ua.account
                                if (!acc.isMobile) {
                                    if (Api.account_regint(acc.accp) > 0) {
                                        Api.account_set_regint(acc.accp, 0)
                                        Api.ua_unregister(ua.uap)
                                    }
                                    else {
                                        Api.account_set_regint(acc.accp, acc.configuredRegInt)
                                        Api.ua_register(ua.uap)
                                    }
                                    acc.regint = Api.account_regint(acc.accp)
                                    Account.saveAccounts()
                                }
                            }
                        }
                    )
            )
            Icon(
                imageVector = if (expanded)
                    Icons.Filled.KeyboardArrowUp
                else
                    Icons.Filled.KeyboardArrowDown,
                contentDescription = null
            )
            androidx.compose.material3.DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
            ) {
                val visibleUas = uas.value.filter { ua ->
                    !ua.account.isMobile || BaresipService.instance?.isSimReady() == true
                }
                visibleUas.forEachIndexed { index, ua ->
                    val acc = ua.account
                    DropdownMenuItem(
                        onClick = {
                            if (checkLockedAndToast(ctx)) return@DropdownMenuItem
                            expanded = false
                            spinToAor(viewModel, acc.aor)
                        },
                        text = { Text(
                            text = acc.text(),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ) },
                        leadingIcon = {
                            Icon(
                                imageVector = ImageVector.vectorResource(uasStatus.value[acc.aor]!!),
                                contentDescription = null,
                                tint = Color.Unspecified,
                            )
                        }
                    )
                    if (index < visibleUas.size - 1)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
}

@Composable
private fun CallUriRow(
    ctx: Context,
    viewModel: ViewModel,
    call: Call?,
    dialerState: ViewModel.DialerState?
) {

    val isDialer = dialerState != null

    var filteredSuggestions by remember {
        mutableStateOf<List<Triple<Contact, AnnotatedString, Contact.ContactUri?>>>(emptyList())
    }
    val focusRequester = remember { FocusRequester() }
    val lazyListState = rememberLazyListState()
    val isDialpadVisible by viewModel.isDialpadVisible.collectAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = if (isDialer) dialerState.callUri.value else call!!.callUri.value,
                readOnly = if (isDialer) !dialerState.callUriEnabled.value else !call!!.callUriEnabled.value,
                singleLine = true,
                onValueChange = { input ->
                    if (isDialer)
                        if (input != dialerState.callUri.value) {
                            dialerState.callUri.value = input
                            dialerState.redialUri = ""
                            val account = Account.ofAor(viewModel.selectedAor.value)
                            if (account != null) account.resumeUri = input
                            if (input == "") {
                                dialerState.showCallButton.value = true
                                dialerState.showCallConferenceButton.value = account != null && account.conferenceCalls && !account.isMobile
                            }
                            if (input.length > 1) {
                                val normalizedInput = Utils.unaccent(input)
                                val numericInput = input.filter { c -> c.isDigit() || c == '+' }
                                val currentAor = viewModel.selectedAor.value
                                val account = Account.ofAor(currentAor)
                                val isMobile = account?.isMobile == true
                                val e164Input = if (account != null && numericInput.isNotEmpty())
                                    Utils.e164Uri("tel:$numericInput", account.countryCode).substring(4)
                                else
                                    ""
                                filteredSuggestions = BaresipService.contacts.flatMap { contact ->
                                    val nameMatch = Utils.unaccent(contact.name()).contains(normalizedInput, ignoreCase = true)
                                    val uris = contact.uris().filter { u ->
                                        !Utils.uriMatch(u.uri, currentAor) && (!isMobile || u.uri.startsWith("tel:"))
                                    }
                                    val matchingUris = uris.filter { u ->
                                        (u.uri.startsWith("tel:") && numericInput.isNotEmpty() &&
                                                (u.uri.substring(4).contains(numericInput) ||
                                                        (e164Input != "" && u.uri.substring(4).contains(e164Input)))) ||
                                                (!isMobile && u.uri.startsWith("sip:") &&
                                                        Utils.uriUserPart(u.uri).contains(normalizedInput, ignoreCase = true))
                                    }
                                    if (nameMatch) {
                                        val annotatedName = Utils.buildAnnotatedStringWithHighlight(contact.name(), input)
                                        if (uris.isEmpty()) {
                                            if (!isMobile)
                                                listOf(Triple(contact, annotatedName, null))
                                            else
                                                emptyList()
                                        }
                                        else
                                            uris.map { Triple(contact, annotatedName, it) }
                                    }
                                    else if (matchingUris.isNotEmpty())
                                        matchingUris.map { Triple(contact, AnnotatedString(contact.name()), it) }
                                    else
                                        emptyList()
                                }
                            }
                            dialerState.showSuggestions.value = input.length > 1
                        }
                },
                trailingIcon = {
                    if (isDialer && dialerState.callUriEnabled.value && dialerState.callUri.value.isNotEmpty())
                        Icon(Icons.Outlined.Clear,
                            contentDescription = null,
                            modifier = Modifier.clickable {
                                if (dialerState.showSuggestions.value)
                                    dialerState.showSuggestions.value = false
                                dialerState.callUri.value = ""
                                val account = Account.ofAor(viewModel.selectedAor.value)
                                if (account != null) account.resumeUri = ""
                                dialerState.showCallButton.value = true
                                dialerState.showCallConferenceButton.value = account != null &&
                                        account.conferenceCalls && !account.isMobile
                                dialerState.showCallVideoButton.value = true
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 2.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        if (isDialer) {
                            val account = Account.ofAor(viewModel.selectedAor.value)
                            if (account != null && account.numericKeypad)
                                if (!isDialpadVisible) viewModel.toggleDialpadVisibility()
                        }
                    },
                label = {
                    Text(
                        text = if (isDialer)
                            dialerState.callUriLabel.value
                        else
                            call!!.callUriLabel.value,
                        fontSize = 18.sp
                    )
                },
                textStyle = TextStyle(fontSize = 18.sp),
                keyboardOptions = if (isDialpadVisible)
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Default
                    )
                else
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Default
                    )
            )
            if (!isDialer && call!!.callUri2.value != "") {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = call.callUri2.value,
                    readOnly = true,
                    singleLine = true,
                    onValueChange = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    label = { Text(text = call.callUriLabel2.value, fontSize = 18.sp) },
                    textStyle = TextStyle(fontSize = 18.sp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(8.dp))
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .animateContentSize()
            ) {
                if (isDialer && dialerState.showSuggestions.value && filteredSuggestions.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScrollbar(state = lazyListState, width = 6.dp),
                            horizontalAlignment = Alignment.Start,
                            state = lazyListState
                        ) {
                            itemsIndexed(
                                items = filteredSuggestions,
                                key = { index, item -> "${item.first.id()}:${item.third?.uri ?: ""}:${item.third?.label ?: ""}:$index" }
                            ) { _, [contact, annotatedName, matchingUri] ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val aor = viewModel.selectedAor.value
                                            val account = Account.ofAor(aor)
                                            val uri = matchingUri?.uri
                                                ?: contact.uris().firstOrNull {
                                                    account == null || !account.isMobile || it.uri.startsWith("tel:")
                                                }?.uri
                                                ?: contact.name()
                                            if (account != null) {
                                                val friendly = Utils.friendlyUri(ctx, uri, account, unique = true)
                                                dialerState.callUri.value = friendly
                                                dialerState.redialUri = uri
                                                account.resumeUri = friendly
                                            }
                                            else
                                                dialerState.callUri.value = uri.substringAfter(":")
                                            dialerState.showSuggestions.value = false
                                        }
                                        .padding(12.dp)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = annotatedName,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 18.sp
                                        )
                                        if (matchingUri != null) {
                                            val uriPart = matchingUri.uri.substringAfter(":")
                                            val annotatedUri = if (matchingUri.uri.startsWith("sip:")) {
                                                val userPart = Utils.uriUserPart(matchingUri.uri)
                                                val restPart = uriPart.substring(userPart.length)
                                                buildAnnotatedString {
                                                    append(Utils.buildAnnotatedStringWithHighlight(userPart, dialerState.callUri.value))
                                                    append(restPart)
                                                }
                                            }
                                            else {
                                                val highlightPart = dialerState.callUri.value.filter { c -> c.isDigit() || c == '+' }
                                                Utils.buildAnnotatedStringWithHighlight(uriPart, highlightPart)
                                            }
                                            Text(
                                                text = buildAnnotatedString {
                                                    if (matchingUri.label.isNotEmpty())
                                                        append("${matchingUri.label} ")
                                                    append(annotatedUri)
                                                },
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (call != null && !call.ua.account.isMobile && call.showCallTimer.value)
            CallTimer(
                initialDurationSeconds = call.callDuration.toLong(),
                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
            )
    }
}

@Composable
private fun CallTimer(
    initialDurationSeconds: Long,
    modifier: Modifier = Modifier
) {
    val startTime = remember(initialDurationSeconds) {
        SystemClock.elapsedRealtime() - (initialDurationSeconds * 1000L)
    }

    var timeText by remember { mutableStateOf("") }

    LaunchedEffect(startTime) {
        while (true) {
            val now = SystemClock.elapsedRealtime()
            val elapsedMillis = now - startTime
            val seconds = if (elapsedMillis > 0) elapsedMillis / 1000 else 0
            timeText = android.text.format.DateUtils.formatElapsedTime(seconds)
            delay(1000L.milliseconds)
        }
    }

    Text(
        text = timeText,
        fontSize = 16.sp,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
    )
}

@Composable
private fun CallRow(
    ctx: Context,
    viewModel: ViewModel,
    call: Call?,
    dialerState: ViewModel.DialerState?
) {

    val isDialer = dialerState != null
    val isDialpadVisible by viewModel.isDialpadVisible.collectAsState()

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isDialer || call?.showCancelButton?.value == true ||
                call?.showAnswerRejectButtons?.value == true)
            Arrangement.Center
        else
            Arrangement.SpaceBetween
    ) {
        if (isDialer) {

            if (dialerState.showCallButton.value)
                IconButton(
                    modifier = Modifier.size(48.dp),
                    enabled = dialerState.callButtonsEnabled.value,
                    onClick = {
                        if (!dialerState.callButtonsEnabled.value) return@IconButton
                        dialerState.showCallConferenceButton.value = false
                        dialerState.showCallVideoButton.value = false
                        dialerState.showSuggestions.value = false
                        callClick(ctx, viewModel, dialerState, false)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        modifier = Modifier.size(42.dp),
                        tint = colorResource(
                            if (dialerState.callButtonsEnabled.value)
                                R.color.colorTrafficGreen
                            else
                                R.color.colorTrafficYellow
                        ),
                        contentDescription = null,
                    )
                }

            if (dialerState.showCallConferenceButton.value) {
                if (dialerState.showCallButton.value) Spacer(modifier = Modifier.width(48.dp))
                IconButton(
                    modifier = Modifier.size(48.dp),
                    enabled = dialerState.callButtonsEnabled.value,
                    onClick = {
                        if (!dialerState.callButtonsEnabled.value) return@IconButton
                        dialerState.showCallButton.value = false
                        dialerState.showCallVideoButton.value = false
                        dialerState.showSuggestions.value = false
                        callClick(ctx, viewModel, dialerState, false)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddIcCall,
                        modifier = Modifier.size(42.dp),
                        tint = colorResource(
                            if (dialerState.callButtonsEnabled.value)
                                R.color.colorTrafficGreen
                            else
                                R.color.colorTrafficYellow
                        ),
                        contentDescription = null,
                    )
                }
            }

            if (dialerState.showCallVideoButton.value) {
                if (dialerState.showCallButton.value || dialerState.showCallConferenceButton.value)
                    Spacer(modifier = Modifier.width(48.dp))
                IconButton(
                    modifier = Modifier.size(48.dp),
                    enabled = dialerState.callButtonsEnabled.value,
                    onClick = {
                        if (!dialerState.callButtonsEnabled.value) return@IconButton
                        dialerState.showCallButton.value = false
                        dialerState.showCallConferenceButton.value = false
                        dialerState.showSuggestions.value = false
                        callClick(ctx, viewModel, dialerState, true)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.VideoCall,
                        modifier = Modifier.size(48.dp),
                        tint = colorResource(
                            if (dialerState.callButtonsEnabled.value)
                                R.color.colorTrafficGreen
                            else
                                R.color.colorTrafficYellow
                        ),
                        contentDescription = null,
                    )
                }
            }
        }

        else {  // Not dialer

            if (call!!.showCancelButton.value) {
                IconButton(  // Cancel button
                    modifier = Modifier.size(48.dp),
                    enabled = !call.terminated.value,
                    onClick = {
                        if (call.terminated.value) return@IconButton
                        call.terminated.value = true
                        Log.d(TAG, "AoR ${call.ua.account.aor} canceling call ${call.callp}")
                        call.hangup(487, "Request Terminated")
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        modifier = Modifier.size(42.dp),
                        tint = colorResource(R.color.colorTrafficRed),
                        contentDescription = null,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            if (call.showHangupButton.value && call.conferenceCall)
                IconButton(
                    modifier = Modifier.size(48.dp),
                    enabled = !call.terminated.value,
                    onClick = {
                        if (call.terminated.value) return@IconButton
                        call.terminated.value = true
                        Log.d(TAG, "AoR ${call.ua.account.aor} hanging up call ${call.callp}")
                        call.hangup(487, "Request Terminated")
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        modifier = Modifier.size(42.dp),
                        tint = colorResource(R.color.colorTrafficRed),
                        contentDescription = null,
                    )
                }

            if (call.showHangupButton.value && !call.conferenceCall) {
                if (call.videoIcon.value != Video.NONE)
                    IconButton(
                        modifier = Modifier.size(48.dp).padding(start = 4.dp),
                        onClick = {
                            if (checkLockedAndToast(ctx) || call.callOnHold.value || call.held)
                                return@IconButton
                            call.videoIcon.value = Video.PENDING
                            videoClick(ctx, call)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoCall,
                            modifier = Modifier.size(48.dp),
                            tint = if (call.videoIcon.value == Video.PENDING)
                                colorResource(R.color.colorTrafficYellow)
                            else
                                MaterialTheme.colorScheme.secondary,
                            contentDescription = null,
                        )
                    }

                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                        if (checkLockedAndToast(ctx)) return@IconButton
                        if (call.callOnHold.value) {
                            Log.d(TAG, "User requested resume for ${call.callp}")
                            call.resume() // This automatically holds other calls
                        }
                        else {
                            Log.d(TAG, "User requested hold for ${call.callp}")
                            call.hold()
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PauseCircle,
                        modifier = Modifier.size(42.dp),
                        tint = if (call.callOnHold.value)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.secondary,
                        contentDescription = null,
                    )
                }
            }

            var showTransferDialog by remember { mutableStateOf(false) }

            if (call.showHangupButton.value && !call.conferenceCall && !call.ua.account.isMobile)
                IconButton(
                    modifier = Modifier.size(48.dp),
                    enabled = call.transferButtonEnabled.value,
                    onClick = {
                        if (checkLockedAndToast(ctx)) return@IconButton
                        if (call.onHoldCall != null) {
                            if (!Api.call_supported(call.callp, Api.REPLACES)) {
                                alertTitle.value = ctx.getString(R.string.notice)
                                alertMessage.value = ctx.getString(R.string.replaces_not_supported)
                                showAlert.value = true
                            }
                            else {
                                call.hold()
                                if (!call.executeTransfer()) {
                                    alertTitle.value = ctx.getString(R.string.notice)
                                    alertMessage.value = ctx.getString(R.string.transfer_failed)
                                    showAlert.value = true
                                }
                            }
                        }
                        else
                            showTransferDialog = true
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowCircleRight,
                        modifier = Modifier.size(42.dp),
                        tint = if (call.callTransfer.value)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.secondary,
                        contentDescription = null,
                    )
                }

            if (showTransferDialog) {

                val showDialog = remember { mutableStateOf(true) }
                val blindChecked = remember { mutableStateOf(true) }

                if (showDialog.value)
                    BasicAlertDialog(
                        onDismissRequest = {
                            viewModel.requestHideKeyboard()
                            showDialog.value = false
                            showTransferDialog = false
                        }
                    ) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, start = 16.dp, end = 16.dp, bottom = 0.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.call_transfer),
                                    fontSize = 20.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                var transferUri by remember { mutableStateOf("") }
                                var filteredSuggestions by remember {
                                    mutableStateOf<List<Triple<Contact, AnnotatedString, Contact.ContactUri?>>>(emptyList())
                                }
                                val focusRequester = remember { FocusRequester() }
                                val lazyListState = rememberLazyListState()
                                OutlinedTextField(
                                    value = transferUri,
                                    singleLine = true,
                                    onValueChange = { input ->
                                        if (input != transferUri) {
                                            transferUri = input
                                            if (input.length > 1) {
                                                val normalizedInput = Utils.unaccent(input)
                                                val numericInput = input.filter { c -> c.isDigit() || c == '+' }
                                                val currentAor = call.ua.account.aor
                                                val isMobile = call.ua.account.isMobile
                                                filteredSuggestions = BaresipService.contacts.flatMap { contact ->
                                                    val nameMatch = Utils.unaccent(contact.name())
                                                        .contains(normalizedInput, ignoreCase = true)
                                                    val uris = contact.uris().filter { u ->
                                                        !Utils.uriMatch(u.uri, currentAor) && (!isMobile || u.uri.startsWith("tel:"))
                                                    }
                                                    val matchingUris = uris.filter { u ->
                                                        (u.uri.startsWith("tel:") && numericInput.isNotEmpty() &&
                                                                u.uri.substring(4).contains(numericInput)) ||
                                                                (!isMobile && u.uri.startsWith("sip:") &&
                                                                        Utils.uriUserPart(u.uri).contains(normalizedInput, ignoreCase = true))
                                                    }
                                                    if (nameMatch) {
                                                        val annotatedName = Utils.buildAnnotatedStringWithHighlight(contact.name(), input)
                                                        if (uris.isEmpty()) {
                                                            if (!isMobile)
                                                                listOf(Triple(contact, annotatedName, null))
                                                            else
                                                                emptyList()
                                                        }
                                                        else
                                                            uris.map { Triple(contact, annotatedName, it) }
                                                    }
                                                    else if (matchingUris.isNotEmpty())
                                                        matchingUris.map { Triple(contact, AnnotatedString(contact.name()), it) }
                                                    else
                                                        emptyList()
                                                }
                                            }
                                            call.showSuggestions.value = transferUri.length > 1
                                        }
                                    },
                                    trailingIcon = {
                                        if (transferUri.isNotEmpty())
                                            Icon(
                                                Icons.Outlined.Clear,
                                                contentDescription = null,
                                                modifier = Modifier.clickable {
                                                    if (call.showSuggestions.value)
                                                        call.showSuggestions.value = false
                                                    else
                                                        transferUri = ""
                                                },
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 4.dp,
                                            end = 4.dp,
                                            top = 12.dp,
                                            bottom = 2.dp
                                        )
                                        .focusRequester(focusRequester),
                                    label = { Text(stringResource(R.string.transfer_destination)) },
                                    textStyle = TextStyle(fontSize = 18.sp),
                                    keyboardOptions = if (isDialpadVisible)
                                        KeyboardOptions(keyboardType = KeyboardType.Phone)
                                    else
                                        KeyboardOptions(keyboardType = KeyboardType.Text)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(8.dp, RoundedCornerShape(8.dp))
                                        .background(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .animateContentSize()
                                ) {
                                    if (call.showSuggestions.value && filteredSuggestions.isNotEmpty()) {
                                        Box(modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 150.dp)) {
                                            LazyColumn(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .verticalScrollbar(
                                                        state = lazyListState,
                                                        width = 6.dp,
                                                    ),
                                                horizontalAlignment = Alignment.Start,
                                                state = lazyListState,
                                            ) {
                                                itemsIndexed(
                                                    items = filteredSuggestions,
                                                    key = { index, item -> "${item.first.id()}:${item.third?.uri ?: ""}:${item.third?.label ?: ""}:$index" }
                                                ) { _, [contact, annotatedName, matchingUri] ->
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable {
                                                                val uri = matchingUri?.uri ?: contact.uris().firstOrNull()?.uri ?: contact.name()
                                                                transferUri = Utils.friendlyUri(ctx, uri, call.ua.account, unique = true)
                                                                call.showSuggestions.value = false
                                                            }
                                                            .padding(12.dp)
                                                    ) {
                                                        Column(modifier = Modifier.fillMaxWidth()) {
                                                            Text(
                                                                text = annotatedName,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                fontSize = 18.sp
                                                            )
                                                            if (matchingUri != null) {
                                                                val uriPart = matchingUri.uri.substringAfter(":")
                                                                val annotatedUri = if (matchingUri.uri.startsWith("sip:")) {
                                                                    val userPart = Utils.uriUserPart(matchingUri.uri)
                                                                    val restPart = uriPart.substring(userPart.length)
                                                                    buildAnnotatedString {
                                                                        append(Utils.buildAnnotatedStringWithHighlight(userPart, transferUri))
                                                                        append(restPart)
                                                                    }
                                                                }
                                                                else {
                                                                    val highlightPart = transferUri.filter { c -> c.isDigit() || c == '+' }
                                                                    Utils.buildAnnotatedStringWithHighlight(uriPart, highlightPart)
                                                                }
                                                                Text(
                                                                    text = buildAnnotatedString {
                                                                        if (matchingUri.label.isNotEmpty())
                                                                            append("${matchingUri.label} ")
                                                                        append(annotatedUri)
                                                                    },
                                                                    fontSize = 14.sp,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (call.replaces())
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Start,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = stringResource(R.string.blind),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(8.dp),
                                            )
                                            Switch(
                                                checked = blindChecked.value,
                                                onCheckedChange = {
                                                    blindChecked.value = true
                                                }
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = stringResource(R.string.attended),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(8.dp),
                                            )
                                            Switch(
                                                checked = !blindChecked.value,
                                                onCheckedChange = {
                                                    blindChecked.value = false
                                                }
                                            )
                                        }
                                    }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            viewModel.requestHideKeyboard()
                                            showDialog.value = false
                                            showTransferDialog = false
                                        },
                                        modifier = Modifier.padding(end = 32.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.cancel),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            call.showSuggestions.value = false
                                            var uriText = transferUri.trim()
                                            if (uriText.isNotEmpty()) {
                                                val uris = Contact.contactUris(uriText)
                                                if (uris.size > 1) {
                                                    selectItems.value = uris.map { it.label.ifEmpty { it.uri.substringAfter(":") } }
                                                    selectItemAction.value = { index ->
                                                        val uri = uris[index].uri
                                                        transfer(
                                                            ctx,
                                                            viewModel,
                                                            call.ua,
                                                            if (Utils.isTelNumber(uri)) "tel:$uri" else uri,
                                                            !blindChecked.value
                                                        )
                                                        showSelectItemDialog.value = false
                                                    }
                                                    showSelectItemDialog.value = true
                                                }
                                                else {
                                                    if (uris.size == 1) uriText = uris[0].uri
                                                    transfer(
                                                        ctx,
                                                        viewModel,
                                                        call.ua,
                                                        if (Utils.isTelNumber(uriText)) "tel:$uriText" else uriText,
                                                        !blindChecked.value
                                                    )
                                                }
                                                viewModel.requestHideKeyboard()
                                                showDialog.value = false
                                                showTransferDialog = false
                                            }
                                        },
                                        modifier = Modifier.padding(end = 16.dp),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (blindChecked.value)
                                                    R.string.transfer
                                                else
                                                    R.string.call
                                            ).uppercase(),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

            }

            val focusRequester = remember { FocusRequester() }
            val shouldRequestFocus by call.focusDtmf
            val interactionSource = remember { MutableInteractionSource() }
            if (call.showHangupButton.value) {
                val dtmfState = rememberTextFieldState(call.dtmfText.value.text)
                val currentText = dtmfState.text.toString()
                LaunchedEffect(currentText) {
                    if (currentText != call.dtmfText.value.text) {
                        if (currentText.length > call.dtmfText.value.text.length) {
                            val addedChars = currentText.substring(call.dtmfText.value.text.length)
                            val newTypes = call.dtmfTypes.value.toMutableList()
                            for (char in addedChars)
                                if (char.isDigit() || char == '*' || char == '#') {
                                    Log.d(TAG, "Got DTMF digit '$char'")
                                    call.sendDigit(char)
                                    newTypes.add(false)
                                }
                            call.dtmfTypes.value = newTypes
                        }
                        else if (currentText.length < call.dtmfText.value.text.length) {
                            if (currentText.length <= call.dtmfTypes.value.size)
                                call.dtmfTypes.value = call.dtmfTypes.value.take(currentText.length)
                        }
                        call.dtmfText.value = TextFieldValue(currentText, selection = TextRange(currentText.length))
                    }
                }
                LaunchedEffect(call.dtmfText.value.text) {
                    if (dtmfState.text.toString() != call.dtmfText.value.text)
                        dtmfState.edit { replace(0, length, call.dtmfText.value.text) }
                }
                OutlinedTextField(
                    state = dtmfState,
                    modifier = Modifier.width(80.dp).focusRequester(focusRequester),
                    enabled = call.dtmfEnabled.value,
                    textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    label = { Text(stringResource(R.string.dtmf), style = TextStyle(fontSize = 12.sp)) },
                    outputTransformation = DtmfOutputTransformation,
                    interactionSource = interactionSource,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    contentPadding = OutlinedTextFieldDefaults.contentPaddingWithLabel()
                )
            }

            if (call.ua.account.isMobile && call.showCallTimer.value)
                CallTimer(
                    initialDurationSeconds = call.callDuration.toLong(),
                    modifier = Modifier.padding(end = 2.dp, top = 6.dp)
                )

            if (call.showHangupButton.value)
                LaunchedEffect(shouldRequestFocus) {
                    if (shouldRequestFocus) {
                        focusRequester.requestFocus()
                        call.focusDtmf.value = false
                    }
                }

            if (call.showHangupButton.value && call.securityIconTint.value != -1)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (checkLockedAndToast(ctx)) return@clickable
                            when (call.securityIconTint.value) {
                                R.color.colorTrafficRed -> {
                                    alertTitle.value = ctx.getString(R.string.alert)
                                    alertMessage.value = ctx.getString(R.string.call_not_secure)
                                    showAlert.value = true
                                }
                                R.color.colorTrafficYellow -> {
                                    alertTitle.value = ctx.getString(R.string.alert)
                                    alertMessage.value = ctx.getString(R.string.peer_not_verified)
                                    showAlert.value = true
                                }
                                R.color.colorTrafficGreen -> {
                                    dialogTitle.value = ctx.getString(R.string.info)
                                    dialogMessage.value = ctx.getString(R.string.call_is_secure)
                                    firstText.value = ctx.getString(R.string.cancel)
                                    onFirstClicked.value = {}
                                    secondText.value = ""
                                    lastText.value = ctx.getString(R.string.unverify)
                                    onLastClicked.value = {
                                        if (Api.cmd_exec("zrtp_unverify " + call.zid) != 0)
                                            Log.e(TAG, "Command 'zrtp_unverify ${call.zid}' failed")
                                        else
                                            call.securityIconTint.value = R.color.colorTrafficYellow
                                    }
                                    showDialog.value = true
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (call.securityIconTint.value == R.color.colorTrafficRed)
                            Icons.Filled.LockOpen
                        else
                            Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = colorResource(call.securityIconTint.value)
                    )
                }

            if (call.showHangupButton.value && !call.ua.account.isMobile)
                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                        val stats = call.stats("audio")
                        if (stats.isNotEmpty() && call.startTime != null) {
                            val parts = ArrayList(stats.split(","))
                            if (parts[2] == "0/0") {
                                parts[2] = "?/?"
                                parts[3] = "?/?"
                                parts[4] = "?/?"
                            }
                            val codecs = call.audioCodecs().split(',')
                            val duration = call.duration()
                            val txCodec = codecs[0].split("/")
                            val rxCodec = codecs[1].split("/")
                            alertTitle.value = ctx.getString(R.string.call_info)
                            alertMessage.value =
                                "${String.format(ctx.getString(R.string.duration), duration)}\n" +
                                        "${ctx.getString(R.string.codecs)}: \u2192 ${txCodec[0]} ${txCodec[1]}Hz ${txCodec[2]}ch /\n " +
                                        "    \u2190 ${rxCodec[0]} ${rxCodec[1]}Hz ${rxCodec[2]}ch\n" +
                                        "${String.format(ctx.getString(R.string.rate), parts[0])}\n" +
                                        "${String.format(ctx.getString(R.string.average_rate), parts[1])}\n" +
                                        "${ctx.getString(R.string.packets)}: ${parts[2]}\n" +
                                        "${ctx.getString(R.string.lost)}: ${parts[3]}\n" +
                                        String.format(ctx.getString(R.string.jitter), parts[4])
                            showAlert.value = true
                        }
                        else {
                            alertTitle.value = ctx.getString(R.string.call_info)
                            alertMessage.value = ctx.getString(R.string.call_info_not_available)
                            showAlert.value = true
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                        contentDescription = null,
                    )
                }

            if (call.showAnswerRejectButtons.value) {

                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                        answer(ctx, call, false)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        modifier = Modifier.size(42.dp),
                        tint = colorResource(R.color.colorTrafficGreen),
                        contentDescription = null,
                    )
                }

                if (call.hasVideo()) {
                    Spacer(Modifier.width(48.dp))
                    IconButton(
                        modifier = Modifier.size(48.dp),
                        onClick = {
                            answer(ctx, call, true)
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            modifier = Modifier.size(42.dp),
                            tint = colorResource(R.color.colorTrafficGreen),
                            contentDescription = null,
                        )
                    }
                }

                Spacer(Modifier.width(48.dp))

                IconButton(
                    modifier = Modifier.size(48.dp),
                    onClick = {
                        reject(call)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        modifier = Modifier.size(42.dp),
                        tint = colorResource(R.color.colorTrafficRed),
                        contentDescription = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnHoldNotice() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        OutlinedButton(
            onClick = {},
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
            modifier = Modifier.padding(16.dp),
            shape = RoundedCornerShape(20)
        ) { Text(text = stringResource(R.string.call_is_on_hold), fontSize = 18.sp) }
    }
}

@Composable
fun VideoLayout(ctx: Context, viewModel: ViewModel, onCloseVideo: () -> Unit) {

    LocalSoftwareKeyboardController.current?.hide()

    var isFrontCamera by remember { mutableStateOf(BaresipService.isCameraFront) }
    val am = ctx.getSystemService(AUDIO_SERVICE) as AudioManager
    val isSpeakerOn by viewModel.isSpeakerOn.collectAsState()
    var isMicMuted by remember { mutableStateOf(BaresipService.isMicMuted) }

    val iconSize = 48.dp

    var call by remember { mutableStateOf<Call?>(null) }

    LaunchedEffect(Unit) {
        val ua = UserAgent.ofAor(viewModel.selectedAor.value)
        if (ua != null) {
            val currentCall = ua.currentCall()
            call = currentCall
            if (currentCall?.videoEnabled() == true && Utils.isCameraAvailable(ctx))
                currentCall.setVideoSource(isFrontCamera)
        }
    }

    // Use a Box to layer the UI controls on top of the video
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // The Video Layer (Must remain AndroidView for the Surface)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                // Assuming VideoView is your custom class from the original code
                val videoView = VideoView(context)

                // Set layout params for the internal surface if needed
                videoView.surfaceView.apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                // Return the surfaceView to be rendered by Compose
                videoView.surfaceView
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 32.dp, bottom = 32.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            // Top Left Group
            Column(horizontalAlignment = Alignment.Start) {

                // Camera Switch Button
                if (Utils.isCameraAvailable(ctx)) {
                    IconButton(
                        onClick = {
                            if (call != null) {
                                val targetUiState = !isFrontCamera
                                if (call!!.setVideoSource(targetUiState) != 0)
                                    Log.w(TAG, "Failed to switch camera")
                                else {
                                    isFrontCamera = targetUiState
                                    BaresipService.isCameraFront = targetUiState
                                    Log.d(TAG, "Switched UI to $targetUiState")
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isFrontCamera)
                                Icons.Filled.VideoCameraFront
                            else
                                Icons.Filled.VideoCameraBack,
                            contentDescription = "Camera Switch",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }

                // Snapshot Button
                if (VERSION.SDK_INT >= 29 || Utils.checkPermissions(ctx, arrayOf(WRITE_EXTERNAL_STORAGE))) {
                    Spacer(modifier = Modifier.height(16.dp)) // Gap between buttons
                    IconButton(
                        onClick = {
                            val sdf = SimpleDateFormat("yyyyMMdd_hhmmss", Locale.getDefault())
                            val fileName = "IMG_" + sdf.format(Date()) + ".png"
                            val filePath = Utils.screenshotsPath(fileName)
                            if (Api.cmd_exec("snapshot_recv $filePath") != 0)
                                Log.e(TAG, "Command 'snapshot_recv $filePath' failed")
                            else {
                                MediaActionSound().play(MediaActionSound.SHUTTER_CLICK)
                                android.media.MediaScannerConnection.scanFile(ctx, arrayOf(filePath), null, null)
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Take Snapshot",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }

            // Bottom Left Group
            Column(horizontalAlignment = Alignment.Start) {

                // Security Button
                if (call != null && call!!.securityIconTint.value != -1) {
                    IconButton(
                        onClick = {
                            when (call!!.securityIconTint.value) {
                                R.color.colorTrafficRed -> {
                                    alertTitle.value = ctx.getString(R.string.alert)
                                    alertMessage.value = ctx.getString(R.string.call_not_secure)
                                    showAlert.value = true
                                }

                                R.color.colorTrafficYellow -> {
                                    alertTitle.value = ctx.getString(R.string.alert)
                                    alertMessage.value = ctx.getString(R.string.peer_not_verified)
                                    showAlert.value = true
                                }

                                R.color.colorTrafficGreen -> {
                                    dialogMessage.value = ctx.getString(R.string.call_is_secure)
                                    firstText.value = ctx.getString(R.string.cancel)
                                    onFirstClicked.value = {}
                                    secondText.value = ""
                                    lastText.value = ctx.getString(R.string.unverify)
                                    onLastClicked.value = {
                                        if (Api.cmd_exec("zrtp_unverify " + call!!.zid) != 0)
                                            Log.e(TAG, "Command 'zrtp_unverify ${call!!.zid}' failed")
                                        else
                                            call!!.securityIconTint.value = R.color.colorTrafficYellow
                                    }
                                    showDialog.value = true
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (call!!.securityIconTint.value == R.color.colorTrafficRed)
                                Icons.Filled.LockOpen
                            else
                                Icons.Filled.Lock,
                            contentDescription = "Security Status",
                            tint = colorResource(call!!.securityIconTint.value),
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp)) // Gap between buttons
                }

                // Video Off Button
                IconButton(
                    onClick = {
                        call?.setVideoDirection(Api.SDP_INACTIVE)
                        call?.videoIcon?.value = Video.OFF
                        onCloseVideo()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.VideocamOff,
                        contentDescription = "Turn Video Off",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }

        // Right Side Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 16.dp, top = 32.dp, bottom = 32.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            // Top Right Group
            Column(horizontalAlignment = Alignment.End) {

                // Speaker button
                IconButton(
                    onClick = {
                        val isCurrentlyOn = isSpeakerOn
                        val aor = viewModel.selectedAor.value
                        val ua = uas.value.find { it.account.aor == aor }
                        val call = ua?.currentCall()
                        val connection =
                            if (call != null) ConnectionService.connections[call.callp] else null
                        if (connection != null)
                            @Suppress("DEPRECATION")
                            connection.setAudioRoute(
                                if (isCurrentlyOn)
                                    android.telecom.CallAudioState.ROUTE_EARPIECE
                                else
                                    android.telecom.CallAudioState.ROUTE_SPEAKER
                            )
                        else
                            Utils.toggleSpeakerPhone(am)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.SpeakerPhone,
                        contentDescription = "Toggle speakerphone",
                        tint = if (isSpeakerOn)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(iconSize)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Microphone Toggle
                IconButton(
                    onClick = {
                        isMicMuted = !isMicMuted
                        if (isMicMuted) {
                            viewModel.updateMicIcon(Icons.Filled.MicOff)
                            Api.calls_mute(true)
                        }
                        else {
                            viewModel.updateMicIcon(Icons.Filled.Mic)
                            Api.calls_mute(false)
                        }
                        BaresipService.isMicMuted = isMicMuted
                    }
                ) {
                    Icon(
                        imageVector = if (isMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        contentDescription = "Toggle Microphone",
                        tint = if (isMicMuted)
                            MaterialTheme.colorScheme.error
                        else
                            MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }

            // Bottom Right Group
            Column(horizontalAlignment = Alignment.End) {

                // Call Info Button
                IconButton(
                    onClick = {
                        if (call != null) {
                            val stats = call!!.stats("video")
                            alertTitle.value = ctx.getString(R.string.call_info)
                            if (stats != "") {
                                val parts = stats.split(",")
                                val codecs = call!!.videoCodecs().split(',')
                                val duration = call!!.duration()
                                val txCodec = codecs[0]
                                val rxCodec = codecs[1]
                                alertMessage.value = "${String.format(ctx.getString(R.string.duration), duration)}\n" +
                                        "${ctx.getString(R.string.codecs)}: $txCodec/$rxCodec\n" +
                                        "${String.format(ctx.getString(R.string.rate), parts[0])}\n" +
                                        "${String.format(ctx.getString(R.string.average_rate), parts[1])}\n" +
                                        "${String.format(ctx.getString(R.string.jitter), parts[4])}\n" +
                                        "${ctx.getString(R.string.packets)}: ${parts[2]}\n" +
                                        "${ctx.getString(R.string.lost)}: ${parts[3]}"
                            }
                            else
                                alertMessage.value = ctx.getString(R.string.call_info_not_available)
                            showAlert.value = true
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Call Info",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(iconSize)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Hangup Button
                IconButton(
                    onClick = {
                        if (call != null && !call!!.terminated.value) {
                            call!!.terminated.value = true
                            if (!Utils.isCameraAvailable(ctx))
                                call!!.setVideoDirection(Api.SDP_INACTIVE)
                            Log.d(TAG, "AoR ${call!!.ua.account.aor} hanging up call ${call!!.callp}")
                            call!!.hangup(487, "Request Terminated")
                            onCloseVideo()
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "Hangup",
                        tint = colorResource(R.color.colorTrafficRed),
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }
    }
}

private fun spinToAor(viewModel: ViewModel, aor: String, call: Call? = null, force: Boolean = false) {
    val aorChanged = aor != viewModel.selectedAor.value
    val callChanged = call != viewModel.focusedCall.value
    val statusChanged = call != null && call.status.value != viewModel.focusedCall.value?.status?.value
    if (force || aorChanged || callChanged || statusChanged) {
        if (aorChanged) viewModel.updateSelectedAor(aor)
        viewModel.triggerAccountUpdate(call)
    }
}


private fun callClick(ctx: Context, viewModel: ViewModel, dialerState: ViewModel.DialerState?, video: Boolean) {
    if (viewModel.selectedAor.value != "" && dialerState != null) {
        val uriText = dialerState.callUri.value.trim()
        if (uriText.isNotEmpty()) {
            if (Utils.checkPermissions(ctx, arrayOf(RECORD_AUDIO))) {
                val aor = viewModel.selectedAor.value
                val ua = UserAgent.ofAor(aor)
                val uriToCall = if (dialerState.redialUri != "" &&
                        uriText == Utils.friendlyUri(ctx, dialerState.redialUri, ua!!.account, unique = true))
                    dialerState.redialUri
                else
                    uriText
                dialerState.redialUri = ""
                makeCall(ctx, viewModel, uriToCall, dialerState, video)
            }
            else
                Toast.makeText(ctx, R.string.no_calls, Toast.LENGTH_SHORT).show()
        }
        else {
            val ua = UserAgent.ofAor(viewModel.selectedAor.value) ?: return
            val latestPeerUri = CallHistory.aorLatestPeerUri(ua.account.aor)
            if (latestPeerUri != null) {
                dialerState.redialUri = latestPeerUri
                val friendly = Utils.friendlyUri(ctx, latestPeerUri, ua.account, unique = true)
                dialerState.callUri.value = friendly
                ua.account.resumeUri = friendly
            }
        }
    }
}

fun videoClick(ctx: Context, call: Call) {
    Handler(Looper.getMainLooper()).postDelayed({
        val dir = call.videoRequest
        if (dir != 0) {
            call.videoRequest = 0
            call.setVideoDirection(dir)
        }
        else if (Utils.isCameraAvailable(ctx))
            call.setVideoDirection(Api.SDP_SENDRECV)
        else
            call.setVideoDirection(Api.SDP_RECVONLY)
    }, 250)
    showVideoLayout.value = true
}

private fun makeCall(ctx: Context, viewModel: ViewModel, uriText: String,
                     dialerState: ViewModel.DialerState, videoCall: Boolean, onHoldCallp: Long = 0L) {
    val aor = viewModel.selectedAor.value
    val ua = UserAgent.ofAor(aor) ?: return
    val uris = Contact.contactUrisOfNameOrNumber(uriText, ua.account)
    val resolvedUriText = if (uris.size > 1) {
        selectItems.value = uris.map { it.label.ifEmpty { it.uri.substringAfter(":") } }
        selectItemAction.value = { index ->
            val uri = uris[index].uri
            showSelectItemDialog.value = false
            makeCall(
                ctx,
                viewModel,
                if (Utils.isTelNumber(uri)) "tel:$uri" else uri,
                dialerState,
                videoCall,
                onHoldCallp
            )
        }
        showSelectItemDialog.value = true
        return
    } else if (uris.size == 1)
        uris[0].uri
    else
        uriText
    val peerUri = if (Utils.isTelNumber(resolvedUriText))
        "tel:$resolvedUriText"
    else
        resolvedUriText
    val uri = if (Utils.isTelUri(peerUri)) {
        if (ua.account.isMobile)
            peerUri
        else if (ua.account.telProvider == "") {
            alertTitle.value = ctx.getString(R.string.notice)
            alertMessage.value = String.format(ctx.getString(R.string.no_telephony_provider), aor)
            showAlert.value = true
            return
        }
        else
            Utils.telToSip(peerUri, ua.account)
    }
    else
        Utils.uriComplete(peerUri, aor)
    if (!Utils.checkUri(uri)) {
        alertTitle.value = ctx.getString(R.string.notice)
        alertMessage.value = String.format(ctx.getString(R.string.invalid_sip_or_tel_uri), uri)
        showAlert.value = true
        return
    }
    else if (ua.account.isMobile && !Utils.isTelUri(uri)) {
        alertTitle.value = ctx.getString(R.string.notice)
        alertMessage.value = ctx.getString(R.string.no_telephone_number)
        showAlert.value = true
        return
    }
    else if (ua.account.isMobile && ua.status != circleGreen.getValue(colorblind)) {
        alertTitle.value = ctx.getString(R.string.notice)
        alertMessage.value = Utils.mobileStatusMessage(ctx, ua.status)
        showAlert.value = true
        return
    }
    else if (ua.account.isMobile && !Utils.isDefaultDialer(ctx)) {
        alertTitle.value = ctx.getString(R.string.notice)
        alertMessage.value = ctx.getString(R.string.enable_default_phone)
        showAlert.value = true
        return
    }
    else if (Utils.isAudioMode(ctx,AudioManager.MODE_IN_CALL) &&
            !Call.calls().any { it.ua.account.aor == ua.account.aor })
        Toast.makeText(ctx, R.string.call_already_active, Toast.LENGTH_SHORT).show()
    else if (ua.account.isMobile && Utils.isUssd(uri)) {
        viewModel.dialerState.callButtonsEnabled.value = false
        val baresipService = Intent(ctx, BaresipService::class.java)
        baresipService.action = "Start Call"
        baresipService.putExtra("uap", ua.uap)
        baresipService.putExtra("uri", uri)
        try {
            if (BaresipService.isServiceRunning)
                ctx.startService(baresipService)
            else
                ContextCompat.startForegroundService(ctx, baresipService)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start service: $e")
        }
    }
    else {
        viewModel.dialerState.callButtonsEnabled.value = false
        var error = ""
        val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        if (VERSION.SDK_INT >= 29 && ua.account.isMobile) {
            val phoneAccountHandle = Utils.pstnAccountHandle(ctx)
            if (phoneAccountHandle != null) {
                val extras = Bundle().apply {
                    putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                }
                val callExtras = Bundle()
                callExtras.putBoolean("pstnCall", true)
                callExtras.putString("aor", aor)
                extras.putBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS, callExtras)
                try {
                    Log.i(TAG, "Placing Telecom PSTN call to $uri with uap=${ua.uap}")
                    val extras = Bundle().apply {
                        putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE,
                            BaresipService.getPhoneAccountHandle(ctx, BaresipService.PSTN_ACCOUNT_ID))
                    }
                    val callExtras = Bundle()
                    callExtras.putBoolean("pstnCall", true)
                    callExtras.putString("aor", aor)
                    extras.putBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS, callExtras)
                    val telecomUri = if (uri.startsWith("tel:"))
                        Uri.fromParts("tel", uri.substring(4), null)
                    else
                        uri.toUri()
                    tm.placeCall(telecomUri, extras)
                } catch (e: SecurityException) {
                    error = "placeCall failed: ${e.message}"
                }
            }
            else
                error = "no phone account"
        }
        else {
            val extras = Bundle()
            extras.putParcelable(
                TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE,
                BaresipService.getPhoneAccountHandle(ctx, BaresipService.SIP_ACCOUNT_ID)
            )
            val callExtras = Bundle()
            callExtras.putBoolean("conferenceCall", dialerState.showCallConferenceButton.value)
            callExtras.putBoolean("videoCall", videoCall)
            callExtras.putLong("uap", ua.uap)
            val holdCallp = if (onHoldCallp == 0L && dialerState.showCallConferenceButton.value)
                ua.calls().firstOrNull()?.callp ?: 0L
            else
                onHoldCallp
            if (holdCallp != 0L)
                callExtras.putLong("onHoldCallp", holdCallp)
            extras.putBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS, callExtras)
            try {
                Log.d(TAG, "Placing Telecom SIP call to $uri with uap=${ua.uap}")
                tm.placeCall(uri.toUri(), extras)
            } catch (e: SecurityException) {
                error = "placeCall failed: ${e.message}"
            }
        }
        if (error != "") {
            Log.e(TAG, error)
            viewModel.dialerState.callButtonsEnabled.value = true
        }
        else
            viewModel.viewModelScope.launch {
                delay(5000.milliseconds)
                if (Call.calls().isEmpty()) {
                    Log.d(TAG, "Re-enabling dialer buttons after timeout (no calls)")
                    viewModel.dialerState.callButtonsEnabled.value = true
                }
            }
    }
}

private fun answer(ctx: Context, call: Call, videoCall: Boolean) {
    Log.d(TAG, "AoR ${call.ua.account.aor} answering call from ${call.callUri.value}")
    if (videoCall) {
        val videoDir = if (Utils.isCameraAvailable(ctx))
            Api.SDP_SENDRECV
        else
            Api.SDP_RECVONLY
        call.setMediaDirection(Api.SDP_SENDRECV, videoDir)
    }
    else {
        call.setMediaDirection(Api.SDP_SENDRECV, Api.SDP_INACTIVE)
        call.disableVideoStream(true)
    }
    val intent = Intent(ctx, BaresipService::class.java)
    intent.action = "Call Answer"
    intent.putExtra("uap", call.ua.uap)
    intent.putExtra("callp", call.callp)
    intent.putExtra("video", videoCall)
    ContextCompat.startForegroundService(ctx, intent)
}

private fun reject(call: Call) {
    Log.d(TAG, "AoR ${call.ua.account.aor} rejecting call ${call.callp} from ${call.callUri.value}")
    call.reject()
}

private fun transfer(ctx: Context, viewModel: ViewModel, ua: UserAgent, uriText: String, attended: Boolean) {
    val uri = if (Utils.isTelUri(uriText))
        Utils.telToSip(uriText, ua.account)
    else
        Utils.uriComplete(uriText, ua.account.aor)
    if (!Utils.checkUri(uri)) {
        alertTitle.value = ctx.getString(R.string.notice)
        alertMessage.value = String.format(ctx.getString(R.string.invalid_sip_or_tel_uri), uri)
        showAlert.value = true
    }
    else {
        val call = ua.currentCall()
        if (call != null) {
            if (attended) {
                if (call.hold()) {
                    call.onhold = true
                    call.referTo = uri
                    makeCall(ctx, viewModel, uri, viewModel.dialerState, false, call.callp)
                    showCall(ctx, viewModel, ua, call)
                }
            }
            else {
                call.hold()
                if (!call.transfer(uri)) {
                    alertTitle.value = ctx.getString(R.string.notice)
                    alertMessage.value = ctx.getString(R.string.transfer_failed)
                    showAlert.value = true
                }
            }
            showCall(ctx, viewModel, ua)
        }
    }
}

private fun showCall(ctx: Context, viewModel: ViewModel, ua: UserAgent?, showCall: Call? = null) {
    if (ua == null)
        return
    val call = showCall ?: ua.currentCall()
    val aor = ua.account.aor
    val callp = call?.callp ?: 0L
    val status = call?.status?.value ?: "idle"
    val security = call?.security ?: -1

    if (viewModel.isUIRedundant(aor, callp, status, security)) return

    if (call == null) {
        pullToRefreshEnabled.value = !ua.account.isMobile
        showVideoLayout.value = false
        viewModel.dialerState.callUri.value = ua.account.resumeUri
        viewModel.dialerState.callUriLabel.value = ctx.getString(R.string.outgoing_call_to_dots)
        Handler(Looper.getMainLooper()).postDelayed({
            viewModel.dialerState.callUriEnabled.value = true
        }, 100)
        viewModel.dialerState.showCallButton.value = true
        viewModel.dialerState.showCallConferenceButton.value = ua.account.conferenceCalls && !ua.account.isMobile
        viewModel.dialerState.showCallVideoButton.value = !ua.account.isMobile
        viewModel.dialerState.showSuggestions.value = false
        dialpadButtonEnabled.value = true
        if (BaresipService.isMicMuted) {
            BaresipService.isMicMuted = false
            viewModel.updateMicIcon(Icons.Filled.Mic)
        }
    }
    else {
        viewModel.dialerState.callUri.value = ""
        pullToRefreshEnabled.value = false
        call.callUriEnabled.value = false
        val isLandscape = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (showVideoLayout.value || isLandscape || call.held || call.status.value != "connected") {
            call.focusDtmf.value = false
            call.dtmfEnabled.value = !call.held
            Handler(Looper.getMainLooper()).postDelayed({ viewModel.requestHideKeyboard() }, 25)
        }
        else
            call.dtmfEnabled.value = true
        Log.d(TAG, "Showing call $callp from $aor with status $status")
        when (status) {
            "outgoing", "transferring", "answered" -> {
                call.callUriLabel.value = if (status == "answered")
                    ctx.getString(R.string.incoming_call_from_dots)
                else
                    ctx.getString(R.string.outgoing_call_to_dots)
                call.callUri.value = Utils.friendlyUri(ctx, call.peerUri, ua.account, unique = true)
                call.callUri2.value = ""
                call.showCallTimer.value = false
                call.securityIconTint.value = -1
                call.showCallButton.value = false
                call.showCallVideoButton.value = false
                call.videoIcon.value = Video.NONE
                call.showCancelButton.value = status == "outgoing"
                call.showHangupButton.value = !call.showCancelButton.value
                call.showAnswerRejectButtons.value = false
                call.showOnHoldNotice.value = false
                dialpadButtonEnabled.value = false
            }
            "incoming" -> {
                call.showCallTimer.value = false
                call.securityIconTint.value = -1
                call.callUriLabel.value = ctx.getString(R.string.incoming_call_from_dots)
                call.callUri.value = Utils.friendlyUri(ctx, call.peerUri, ua.account, unique = true)
                val uri = call.diverterUri()
                if (uri != "") {
                    call.callUriLabel2.value = ctx.getString(R.string.diverted_by_dots)
                    call.callUri2.value = Utils.friendlyUri(ctx, uri, ua.account, unique = true)
                }
                else {
                    call.callUri2.value = ""
                }
                call.showCallButton.value = false
                call.showCallVideoButton.value = false
                call.videoIcon.value = Video.NONE
                call.showCancelButton.value = false
                call.showHangupButton.value = false
                call.showAnswerRejectButtons.value = true
                call.showOnHoldNotice.value = false
                dialpadButtonEnabled.value = false
            }
            "connected" -> {
                if (call.referTo != "") {
                    call.callUriLabel.value = ctx.getString(R.string.outgoing_call_to_dots)
                    call.callUri.value = Utils.friendlyUri(ctx, call.referTo, ua.account, unique = true)
                    call.transferButtonEnabled.value = false
                }
                else {
                    if (call.dir == "out")
                        call.callUriLabel.value = ctx.getString(R.string.outgoing_call_to_dots)
                    else
                        call.callUriLabel.value = ctx.getString(R.string.incoming_call_from_dots)
                    call.callUri.value = Utils.friendlyUri(ctx, call.peerUri, ua.account, unique = true)
                    call.transferButtonEnabled.value = !ua.account.isMobile
                }
                call.callUri2.value = ""
                call.callTransfer.value = call.onHoldCall != null
                call.callDuration = call.duration()
                call.showCallTimer.value = true
                if (ua.account.mediaEnc == "")
                    call.securityIconTint.value = -1
                else
                    call.securityIconTint.value = call.security
                call.showCallButton.value = false
                call.showCallVideoButton.value = false
                if (call.hasVideo()) {
                    if (call.videoEnabled()) {
                        call.videoIcon.value = Video.ON
                        showVideoLayout.value = true
                    }
                    else
                        call.videoIcon.value = Video.OFF
                }
                else if (!call.ua.account.isMobile && Utils.isCameraAvailable(ctx))
                    call.videoIcon.value = Video.OFF
                call.showCancelButton.value = false
                call.showHangupButton.value = true
                call.showAnswerRejectButtons.value = false
                call.callOnHold.value = call.onhold
                Handler(Looper.getMainLooper()).postDelayed({
                    call.showOnHoldNotice.value = call.held
                }, 100)
            }
        }
    }
    viewModel.markUIRendered(aor, callp, status, security)
}

fun handleServiceEvent(ctx: Context, viewModel: ViewModel, event: String, params: ArrayList<Any>) {

    fun handleNextEvent(logMessage: String? = null) {
        if (logMessage != null) Log.w(TAG, logMessage)
        synchronized(BaresipService.serviceEvents) {
            if (BaresipService.serviceEvents.isNotEmpty()) {
                val first = BaresipService.serviceEvents.removeAt(0)
                handleServiceEvent(ctx, viewModel, first.event, first.params)
            }
        }
    }

    if (event == "started") {
        val uriString = params[0] as String
        val action = if (params.size > 1 && params[1] is String && (params[1] as String).isNotEmpty())
            params[1] as String
        else
            "dial"
        Log.d(TAG, "Handling service event 'started' with URI '$uriString' and action '$action'")
        if (uriString != "")
            callAction(ctx, viewModel, uriString.toUri(), action)
        else if (viewModel.selectedAor.value == "" && uas.value.isNotEmpty())
            viewModel.updateSelectedAor(uas.value.first().account.aor)
        if (Preferences(ctx).displayTheme != AppCompatDelegate.getDefaultNightMode())
            AppCompatDelegate.setDefaultNightMode(Preferences(ctx).displayTheme)
        handleNextEvent()
        return
    }

    if (event == "stopped") {
        Log.d(TAG, "Handling service event 'stopped' with start error '${params[0]}'")
        if ((params[0] as String) != "")
            handleDialog(
                ctx = ctx,
                title = ctx.getString(R.string.notice),
                message = ctx.getString(R.string.start_failed)
            )
        else {
            (ctx as? Activity)?.finishAndRemoveTask()
            kotlin.system.exitProcess(0)
        }
        handleNextEvent()
        return
    }

    val ev = event.split(",")
    val uap = params[0] as Long

    when (ev[0]) {
        "mic muted" -> {
            val muted = ev[1].toBoolean()
            if (muted)
                viewModel.updateMicIcon(Icons.Filled.MicOff)
            else
                viewModel.updateMicIcon(Icons.Filled.Mic)
            handleNextEvent()
            return
        }
        "speaker update" -> {
            viewModel.updateSpeakerPhoneStatus(ev[1].toBoolean())
            handleNextEvent()
            return
        }
    }

    val ua = UserAgent.ofUap(uap)
    if (ua == null) {
        handleNextEvent("handleServiceEvent '$event' did not find ua $uap")
        return
    }

    Log.d(TAG, "Handling service event '${ev[0]}' for $uap")
    val acc = ua.account
    val aor = ua.account.aor

    when (ev[0]) {
        "imei" -> {
            if (aor == viewModel.selectedAor.value) {
                viewModel.dialerState.callButtonsEnabled.value = true
                viewModel.dialerState.callUri.value = ""
            }
            handleDialog(ctx, ctx.getString(R.string.info), "IMEI: " + (params[2] as String))
            handleNextEvent()
            return
        }
        "ussd response" -> {
            if (aor == viewModel.selectedAor.value) {
                viewModel.dialerState.callButtonsEnabled.value = true
                viewModel.dialerState.callUri.value = ""
            }
            if (acc.callHistory) {
                val history = CallHistory(aor, "tel:" + (params[1] as String), "out")
                history.startTime = GregorianCalendar()
                history.add()
            }
            val response = params[2] as String
            if (response.isNotEmpty())
                handleDialog(ctx, ctx.getString(R.string.info), response)
            handleNextEvent()
            return
        }
        "ussd fail" -> {
            if (aor == viewModel.selectedAor.value) {
                viewModel.dialerState.callButtonsEnabled.value = true
                viewModel.dialerState.callUri.value = ""
            }
            if (acc.callHistory) {
                val history = CallHistory(aor, "tel:" + (params[1] as String), "out")
                history.rejected = true
                history.add()
            }
            handleDialog(ctx, ctx.getString(R.string.error), params[2] as String)
            handleNextEvent()
            return
        }
        "call rejected" -> {}
        "call outgoing" -> {
            val callp = params[1] as Long
            if (!BaresipService.isMainVisible) viewModel.navigateToHome()
            spinToAor(viewModel, aor, Call.ofCallp(callp))
        }
        "call incoming" -> {
            val callp = params[1] as Long
            if (!BaresipService.isMainVisible) viewModel.navigateToHome()
            spinToAor(viewModel, aor, Call.ofCallp(callp))
        }
        "call answered" -> {
            val callp = params[1] as Long
            if (!BaresipService.isMainVisible) viewModel.navigateToHome()
            spinToAor(viewModel, aor, Call.ofCallp(callp))
        }
        "call redirect", "video call redirect" -> {
            val redirectUri = Utils.uriUnescape(ev[1])
            val target = Utils.friendlyUri(ctx, redirectUri, acc)
            if (acc.autoRedirect) {
                redirect(ctx, viewModel, ev[0], ua, redirectUri)
                Toast.makeText(ctx,
                    String.format(ctx.getString(R.string.redirect_notice), target),
                    Toast.LENGTH_SHORT
                ).show()
            }
            else {
                dialogTitle.value = ctx.getString(R.string.redirect_request)
                dialogMessage.value = String.format(ctx.getString(R.string.redirect_request_query), target)
                firstText.value = ""
                secondText.value = ctx.getString(R.string.no)
                onSecondClicked.value = {}
                lastText.value = ctx.getString(R.string.yes)
                onLastClicked.value = {
                    redirect(ctx, viewModel, ev[0], ua, redirectUri)
                }
                showDialog.value = true
            }
        }
        "call established" -> {
            (ctx as? Activity)?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (aor == viewModel.selectedAor.value) {
                viewModel.dialerState.callButtonsEnabled.value = true // Re-enable dialer
                val callp = params[1] as Long
                val call = Call.ofCallp(callp)
                if (call != null) {
                    call.dtmfText.value = TextFieldValue("")
                    call.dtmfTypes.value = emptyList()
                    if (call.videoEnabled()) {
                        Log.d(TAG, "Enabling video layout at call established")
                        if (Utils.isCameraAvailable(ctx))
                            call.setVideoSource(BaresipService.isCameraFront)
                        showVideoLayout.value = true
                    }
                }
            }
        }
        "call update" -> {
            val callp = params[1] as Long
            val call = Call.ofCallp(callp)
            if (call == null) {
                handleNextEvent("handleServiceEvent 'call update' did not find call $callp")
                return
            }
            if (call.status.value == "connected" && call.hasVideo()) {
                if (call.videoEnabled() && Utils.isCameraAvailable(ctx))
                    call.setVideoSource(BaresipService.isCameraFront)
                showVideoLayout.value = true
            }
        }
        "call video request" -> {
            val callp = params[1] as Long
            val dir = params[2] as Int
            val call = Call.ofCallp(callp)
            if (call == null) {
                Log.w(TAG, "Video request call $callp not found")
                return
            }
            call.showOnHoldNotice.value = false
            dialogTitle.value = ctx.getString(R.string.video_request)
            val peerUri = Utils.friendlyUri(ctx, call.peerUri, acc)
            dialogMessage.value = when (dir) {
                1 -> String.format(ctx.getString(R.string.allow_video_recv), peerUri)
                2 -> String.format(ctx.getString(R.string.allow_video_send), peerUri)
                3 -> String.format(ctx.getString(R.string.allow_video), peerUri)
                else -> ""
            }
            firstText.value = ""
            secondText.value = ctx.getString(R.string.no)
            onSecondClicked.value = {}
            lastText.value = ctx.getString(R.string.yes)
            onLastClicked.value = {
                call.videoRequest = dir
                videoClick(ctx, call)
            }
            showDialog.value = true
        }
        "call verify" -> {
            val callp = params[1] as Long
            val call = Call.ofCallp(callp)
            if (call == null) {
                handleNextEvent("Call $callp to be verified is not found")
                return
            }
            dialogTitle.value = ctx.getString(R.string.verify)
            dialogMessage.value = String.format(ctx.getString(R.string.verify_sas), ev[1])
            firstText.value = ""
            secondText.value = ctx.getString(R.string.no)
            onSecondClicked.value = {
                call.security = R.color.colorTrafficYellow
                call.zid = ev[2]
                if (aor == viewModel.selectedAor.value)
                    call.securityIconTint.value = R.color.colorTrafficYellow
                secondText.value = ""
            }
            lastText.value = ctx.getString(R.string.yes)
            onLastClicked.value = {
                call.security = if (Api.cmd_exec("zrtp_verify ${ev[2]}") != 0) {
                    Log.e(TAG, "Command 'zrtp_verify ${ev[2]}' failed")
                    R.color.colorTrafficYellow
                }
                else
                    R.color.colorTrafficGreen
                call.zid = ev[2]
                if (aor == viewModel.selectedAor.value) call.securityIconTint.value = call.security
            }
            showDialog.value = true
        }
        "call verified", "call secure" -> {
            val callp = params[1] as Long
            val call = Call.ofCallp(callp)
            if (call == null) {
                handleNextEvent("Call $callp that is verified is not found")
                return
            }
            if (aor == viewModel.selectedAor.value) call.securityIconTint.value = call.security
        }
        "call transfer", "transfer show" -> {
            if (!BaresipService.isMainVisible)
                viewModel.navigateToHome()
            val callp = params[1] as Long
            val call = Call.ofCallp(callp)
            val target = Utils.friendlyUri(ctx, Utils.uriUnescape(ev[1]), acc)
            dialogTitle.value = if (call != null)
                ctx.getString(R.string.transfer_request)
            else
                ctx.getString(R.string.call_request)
            dialogMessage.value = if (call != null)
                String.format(ctx.getString(R.string.transfer_request_query), target)
            else
                String.format(ctx.getString(R.string.call_request_query), target)
            firstText.value = ""
            secondText.value = ctx.getString(R.string.no)
            onSecondClicked.value = {
                if (call in Call.calls()) call!!.notifySipfrag(603, "Decline")
            }
            lastText.value = ctx.getString(R.string.yes)
            onLastClicked.value = {
                if (call in Call.calls())
                    acceptTransfer(ctx, viewModel, ua, call!!, ev[1])
                else
                    makeCall(ctx, viewModel, ev[1], viewModel.dialerState, false)
            }
            showDialog.value = true
        }
        "transfer accept" -> {
            val callp = params[1] as Long
            val call = Call.ofCallp(callp)
            if (call in Call.calls()) call!!.hangup(487, "Request Terminated")
            makeCall(ctx, viewModel, ev[1], viewModel.dialerState, false)
            showCall(ctx, viewModel, ua)
        }
        "transfer failed" -> {
            showCall(ctx, viewModel, ua)
        }
        "call dtmf" -> {
            val callp = params[1] as Long
            val call = Call.ofCallp(callp)
            if (call != null) {
                val digit = if (ev.size > 1) ev[1] else ""
                if (digit.isNotEmpty()) {
                    val newText = call.dtmfText.value.text + digit
                    call.dtmfText.value = TextFieldValue(newText, selection = TextRange(newText.length))
                    call.dtmfTypes.value = call.dtmfTypes.value + true
                }
            }
        }
        "call closed" -> {
            val calls = Call.calls()
            if (calls.isEmpty()) {
                (ctx as? Activity)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                showVideoLayout.value = false
            }
            viewModel.updateCalls(calls.toList())
            val activity = ctx as? Activity
            if (activity != null) {
                val kgm = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                if (kgm.isKeyguardLocked) {
                    activity.moveTaskToBack(true)
                    return
                }
            }
            if (aor == viewModel.selectedAor.value) {
                viewModel.dialerState.callButtonsEnabled.value = true
                ua.account.resumeUri = ""
                viewModel.triggerAccountUpdate()
            }
        }
        "message", "message show", "message reply" -> {
            Handler(Looper.getMainLooper()).postDelayed({
                viewModel.onNewMessageReceived(aor, params[1] as String)
            }, 200)
        }
        "mwi notify" -> {
            val lines = ev[1].split("\n")
            for (line in lines) {
                if (line.startsWith("Voice-Message:")) {
                    val counts = (line.split(" ")[1]).split("/")
                    acc.vmNew = counts[0].toInt()
                    acc.vmOld = counts[1].toInt()
                    break
                }
            }
        }
        else -> Log.e(TAG, "Unknown event '${ev[0]}'")
    }

    viewModel.updateCalls(Call.calls().toList())
    viewModel.triggerAccountUpdate()
    handleNextEvent()
}

fun handleIntent(ctx: Context, viewModel: ViewModel, intent: Intent, action: String) {
    Log.d(TAG, "Handling intent '$action'")
    val ev = action.split(",")
    when (ev[0]) {
        "call", "video call", "dial", "video dial" -> {
            if (Call.inCall()) {
                Toast.makeText(ctx, ctx.getString(R.string.call_already_active),
                    Toast.LENGTH_SHORT).show()
                return
            }
            val uap = intent.getLongExtra("uap", 0L)
            val ua = UserAgent.ofUap(uap)
            if (ua == null) {
                Log.w(TAG, "handleIntent 'call' did not find ua $uap")
                return
            }
            viewModel.navigateToHome()
            val peer = intent.getStringExtra("peer")!!
            val friendly = Utils.friendlyUri(ctx, peer, ua.account, unique = true)
            viewModel.dialerState.callUri.value = friendly
            viewModel.dialerState.redialUri = peer
            ua.account.resumeUri = friendly
            spinToAor(viewModel, ua.account.aor)
            if (ev[0] == "call") {
                viewModel.dialerState.showCallConferenceButton.value = false
                viewModel.dialerState.showCallVideoButton.value = false
                callClick(ctx, viewModel, viewModel.dialerState, false)
            }
            else if(ev[0] == "video call") {
                viewModel.dialerState.showCallButton.value = false
                viewModel.dialerState.showCallConferenceButton.value = false
                callClick(ctx, viewModel, viewModel.dialerState, true)
            }
        }
        "call show", "call answer" -> {
            val callp = intent.getLongExtra("callp", 0L)
            val call = Call.ofCallp(callp)
            if (call == null) {
                Log.w(TAG, "handleIntent '$action' did not find call $callp")
                return
            }
            viewModel.navigateToHome()
            val ua = call.ua
            spinToAor(viewModel, ua.account.aor, call)
            if (ev[0] == "call answer")
                answer(ctx, call, false)
            else
                BaresipService.postServiceEvent(ServiceEvent(
                    "call incoming",
                    arrayListOf(call.ua.uap, callp),
                    System.nanoTime())
                )
        }
        "call missed" -> {
            val uap = intent.getLongExtra("uap", 0L)
            val ua = UserAgent.ofUap(uap)
            if (ua == null) {
                Log.w(TAG, "handleIntent did not find ua $uap")
                return
            }
            spinToAor(viewModel, ua.account.aor)
            viewModel.navigateToCalls(ua.account.aor)
        }
        "call transfer", "transfer show", "transfer accept" -> {
            val callp = intent.getLongExtra("callp", 0L)
            val call = Call.ofCallp(callp)
            if (call == null) {
                Log.w(TAG, "handleIntent '$action' did not find call $callp")
                // moveTaskToBack(true)
                return
            }
            val uri = if (ev[0] == "call transfer")
                ev[1]
            else
                intent.getStringExtra("uri")!!
            BaresipService.postServiceEvent(ServiceEvent(
                ev[0] + "," + uri,
                arrayListOf(call.ua.uap, callp),
                System.nanoTime())
            )
        }
        "message", "message show", "message reply" -> {
            val uap = intent.getLongExtra("uap", 0L)
            val ua = UserAgent.ofUap(uap)
            if (ua == null) {
                Log.w(TAG, "handleIntent did not find ua $uap")
                return
            }
            spinToAor(viewModel, ua.account.aor)
            BaresipService.postServiceEvent(ServiceEvent(
                ev[0],
                arrayListOf(uap, intent.getStringExtra("peer")!!),
                System.nanoTime())
            )
        }
    }
}

fun handleDialog(ctx: Context, title: String, message: String, action: () -> Unit = {}) {
    dialogTitle.value = title
    dialogMessage.value = message
    firstText.value = ""
    secondText.value = ""
    lastText.value = ctx.getString(R.string.ok)
    onLastClicked.value = { action() }
    showDialog.value = true
}

fun callAction(ctx: Context, viewModel: ViewModel, uri: Uri?, action: String) {
    if (Call.inCall() || uas.value.isEmpty())
        return
    Log.d(TAG, "Action $action to $uri")
    if (uri != null) {
        var uriStr: String
        var uap: Long
        when (uri.scheme) {
            "sip" -> {
                uriStr = Utils.uriUnescape(uri.toString())
                var ua = UserAgent.ofDomain(Utils.uriHostPart(uriStr))
                if (ua == null && uas.value.isNotEmpty())
                    ua = uas.value[0]
                if (ua == null) {
                    Log.w(TAG, "No accounts for '$uriStr'")
                    return
                }
                uap = ua.uap
            }
            "tel" -> {
                uriStr = uri.toString().replace("%2B", "+").replace("%20", "")
                    .filterNot { setOf('-', ' ', '(', ')').contains(it) }
                var account: Account? = null
                for (a in Account.accounts())
                    if (a.telProvider != "") {
                        account = a
                        break
                    }
                if (account == null) {
                    Log.w(TAG, "No telephony providers for '$uriStr'")
                    return
                }
                val ua = UserAgent.ofAor(account.aor)
                if (ua == null) {
                    Log.w(TAG, "No UserAgent for account '${account.aor}'")
                    return
                }
                uap = ua.uap
            }
            else -> {
                Log.w(TAG, "Unsupported URI scheme ${uri.scheme}")
                return
            }
        }
        val intent = Intent(ctx, MainActivity::class.java)
        intent.putExtra("uap", uap)
        intent.putExtra("peer", uriStr)
        handleIntent(ctx, viewModel, intent, action)
    }
}

private fun redirect(ctx: Context, viewModel: ViewModel, event: String, ua: UserAgent, redirectUri: String) {
    if (ua.account.aor != viewModel.selectedAor.value) spinToAor(viewModel, ua.account.aor)
    viewModel.dialerState.callUri.value = redirectUri
    callClick(ctx, viewModel, viewModel.dialerState, event == "video call redirect")
}

private fun acceptTransfer(ctx: Context, viewModel: ViewModel, ua: UserAgent, call: Call, uri: String) {
    val newCallp = ua.callAlloc(call.callp, Api.VIDMODE_OFF)
    if (newCallp != 0L) {
        Log.d(TAG, "Adding outgoing call ${ua.uap}/$newCallp/$uri")
        val newCall = Call(newCallp, ua, uri, "out", "transferring")
        newCall.add()
        if (newCall.connect(uri)) {
            if (ua.account.aor != viewModel.selectedAor.value)
                spinToAor(viewModel, ua.account.aor)
            showCall(ctx, viewModel, ua)
        }
        else {
            Log.w(TAG, "call_connect $newCallp failed")
            call.notifySipfrag(500, "Call Error")
        }
    }
    else {
        Log.w(TAG, "callAlloc for ua ${ua.uap} call ${call.callp} transfer failed")
        call.notifySipfrag(500, "Call Error")
    }
}

private fun backup(ctx: Context, password: String) {
    val files = ArrayList(Utils.BARESIP_FILES)
    File(BaresipService.filesPath).walk().forEach {
        if (it.name.endsWith(".png")) files.add(it.name)
    }
    val zipFile = ctx.getString(R.string.app_name_plus) + ".zip"
    val zipFilePath = BaresipService.filesPath + "/$zipFile"
    if (!Utils.zip(files, zipFile)) {
        Log.w(TAG, "Failed to write zip file '$zipFile'")
        alertTitle.value = ctx.getString(R.string.error)
        alertMessage.value = String.format(ctx.getString(R.string.backup_failed),
            Utils.fileNameOfUri(ctx, downloadsOutputUri!!))
        showAlert.value = true
        downloadsOutputUri = null
        return
    }
    val content = Utils.getFileContents(zipFilePath)
    if (content == null) {
        Log.w(TAG, "Failed to read zip file '$zipFile'")
        alertTitle.value = ctx.getString(R.string.error)
        alertMessage.value = String.format(ctx.getString(R.string.backup_failed),
            Utils.fileNameOfUri(ctx, downloadsOutputUri!!))
        showAlert.value = true
        downloadsOutputUri = null
        return
    }
    if (!Utils.encryptToUri(ctx, downloadsOutputUri!!, content, password)) {
        alertTitle.value = ctx.getString(R.string.error)
        alertMessage.value = String.format(ctx.getString(R.string.backup_failed),
            Utils.fileNameOfUri(ctx, downloadsOutputUri!!))
        showAlert.value = true
        downloadsOutputUri = null
        return
    }
    alertTitle.value = ctx.getString(R.string.info)
    alertMessage.value = String.format(ctx.getString(R.string.backed_up),
        Utils.fileNameOfUri(ctx, downloadsOutputUri!!))
    showAlert.value = true
    Utils.deleteFile(File(zipFilePath))
    downloadsInputUri = null
}

private fun restore(ctx: Context, password: String, onRestartApp: () -> Unit) {
    val zipFile = ctx.getString(R.string.app_name_plus) + ".zip"
    val zipFilePath = BaresipService.filesPath + "/$zipFile"
    val zipData = Utils.decryptFromUri(ctx, downloadsInputUri!!, password)
    if (zipData == null) {
        alertTitle.value = ctx.getString(R.string.error)
        alertMessage.value = String.format(ctx.getString(R.string.restore_failed),
            Utils.fileNameOfUri(ctx, downloadsInputUri!!))
        showAlert.value = true
        downloadsInputUri = null
        return
    }
    if (!Utils.putFileContents(zipFilePath, zipData)) {
        Log.w(TAG, "Failed to write zip file '$zipFile'")
        alertTitle.value = ctx.getString(R.string.error)
        alertMessage.value = String.format(ctx.getString(R.string.restore_failed),
            Utils.fileNameOfUri(ctx, downloadsInputUri!!))
        showAlert.value = true
        downloadsInputUri = null
        return
    }
    if (!Utils.unZip(zipFilePath)) {
        Log.w(TAG, "Failed to unzip file '$zipFile'")
        alertTitle.value = ctx.getString(R.string.error)
        alertMessage.value = String.format(
            ctx.getString(R.string.restore_unzip_failed),
            "baresip",
            BuildConfig.VERSION_NAME
        )
        showAlert.value = true
        downloadsInputUri = null
        return
    }
    Utils.deleteFile(File(zipFilePath))

    File("${BaresipService.filesPath}/recordings").walk().forEach {
        if (it.name.startsWith("dump")) Utils.deleteFile(it)
    }

    Utils.createEmptyFile(BaresipService.filesPath + "/restored")

    dialogTitle.value = ctx.getString(R.string.info)
    dialogMessage.value = ctx.getString(R.string.restored)
    firstText.value = ctx.getString(R.string.cancel)
    onFirstClicked.value = {
        showDialog.value = false
    }
    secondText.value = ""
    lastText.value = ctx.getString(R.string.restart)
    onLastClicked.value = {
        onRestartApp()
        showDialog.value = false
    }
    showDialog.value = true

    downloadsInputUri = null
}

private object DtmfOutputTransformation : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
    }
}
