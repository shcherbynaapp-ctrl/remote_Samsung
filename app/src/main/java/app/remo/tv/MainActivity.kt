package app.remo.tv

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.remo.tv.net.Keys
import app.remo.tv.net.LinkState
import app.remo.tv.notify.RemoteNotification
import app.remo.tv.ui.components.BottomNav
import app.remo.tv.ui.components.Emphasized
import app.remo.tv.ui.components.LocalActions
import app.remo.tv.ui.components.LocalWifiOn
import app.remo.tv.ui.components.RemoteActions
import app.remo.tv.ui.components.Tab
import app.remo.tv.ui.components.ToastHost
import app.remo.tv.ui.screens.AppsScreen
import app.remo.tv.ui.screens.ErrorScreen
import app.remo.tv.ui.screens.IrScreen
import app.remo.tv.ui.screens.KeyboardScreen
import app.remo.tv.ui.screens.NumScreen
import app.remo.tv.ui.screens.OnboardingScreen
import app.remo.tv.ui.screens.PairScreen
import app.remo.tv.ui.screens.RemoteScreen
import app.remo.tv.ui.screens.ScanScreen
import app.remo.tv.ui.screens.LanguageScreen
import app.remo.tv.ui.screens.SettingsScreen
import app.remo.tv.ui.screens.TouchScreen
import app.remo.tv.ui.components.LocalReduceMotion
import app.remo.tv.ui.components.NeonBackdrop
import app.remo.tv.ui.theme.Remo
import app.remo.tv.ui.theme.RemoTheme
import app.remo.tv.ui.theme.isDark
import app.remo.tv.util.Haptic
import app.remo.tv.util.Haptics

private val remoteScreens = setOf(Screen.REMOTE, Screen.TOUCH, Screen.NUM, Screen.APPS, Screen.IR, Screen.KBD)

class MainActivity : ComponentActivity() {
    private val vm: RemoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by vm.settingsFlow.collectAsStateWithLifecycle()
            val dark = isDark(settings.theme)
            val view = LocalView.current
            SideEffect {
                val c = WindowCompat.getInsetsController(window, view)
                c.isAppearanceLightStatusBars = !dark
                c.isAppearanceLightNavigationBars = !dark
            }
            DisposableEffect(settings.keepAwake) {
                if (settings.keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                onDispose { }
            }
            // Language switch rebuilds the whole tree so every text is read again.
            val lang = settings.language
            androidx.compose.runtime.remember(lang) { if (lang != null) app.remo.tv.util.I18n.set(lang) }
            RemoTheme(dark, settings.bigButtons) { androidx.compose.runtime.key(lang) { RemoRoot(vm) { finish() } } }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        volumeKey(keyCode)?.let { key ->
            vm.sendKey(key, repeat = event.repeatCount > 0)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (volumeKey(keyCode) != null) return true
        return super.onKeyUp(keyCode, event)
    }

    /** Phone volume keys drive the TV while a remote screen is open and connected. */
    private fun volumeKey(keyCode: Int): String? {
        if (!vm.settings.volumeKeys || vm.screen !in remoteScreens) return null
        val l = vm.linkFlow.value
        if (!(l.isIr || l.state == LinkState.CONNECTED)) return null
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> Keys.VOLUP
            KeyEvent.KEYCODE_VOLUME_DOWN -> Keys.VOLDOWN
            else -> null
        }
    }
}

@Composable
fun RemoRoot(vm: RemoViewModel, finish: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val settings by vm.settingsFlow.collectAsStateWithLifecycle()
    val link by vm.linkFlow.collectAsStateWithLifecycle()
    val devices by vm.devicesFlow.collectAsStateWithLifecycle()
    val apps by vm.appsFlow.collectAsStateWithLifecycle()
    val haptics = remember { Haptics(context) }

    val actions = remember(view) {
        object : RemoteActions {
            override fun key(key: String, haptic: Haptic, repeat: Boolean): Boolean {
                val ok = vm.sendKey(key, repeat)
                val s = vm.settings
                when {
                    ok -> haptics.perform(view, haptic, s.haptics, s.clickSound && !repeat)
                    !repeat -> haptics.perform(view, Haptic.ERROR, s.haptics, false)
                }
                return ok
            }

            override fun haptic(h: Haptic) {
                val s = vm.settings
                haptics.perform(view, h, s.haptics, s.clickSound)
            }

            override fun toast(text: String, code: String?) = vm.showToast(text, code)
        }
    }

    // Double pulse when a TV gets paired from the pairing screen.
    var wasPairing by remember { androidx.compose.runtime.mutableStateOf(false) }
    LaunchedEffect(link.state, vm.screen) {
        if (vm.screen == Screen.PAIR) wasPairing = true
        if (wasPairing && link.state == LinkState.CONNECTED) {
            actions.haptic(Haptic.PAIRED)
            wasPairing = false
        }
        if (link.state == LinkState.DENIED) actions.haptic(Haptic.ERROR)
    }

    // Mini remote in the shade follows the setting and the current TV.
    LaunchedEffect(settings.notificationRemote, link.device?.name, settings.language) {
        if (settings.notificationRemote && link.device != null) RemoteNotification.show(context, link.device?.name)
        else RemoteNotification.hide(context)
    }

    BackHandler { if (!vm.back()) finish() }

    val reduceMotion = remember {
        AndroidSettings.Global.getFloat(context.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    CompositionLocalProvider(LocalActions provides actions, LocalWifiOn provides vm.wifiOn, LocalReduceMotion provides reduceMotion, app.remo.tv.ui.components.LocalOpenCast provides { vm.go(Screen.CAST) }) {
        val c = Remo.colors
        Box(Modifier.fillMaxSize().background(c.bg)) {
            NeonBackdrop(Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                AnimatedContent(
                    targetState = vm.screen,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        val dir = if (vm.forward) 1 else -1
                        if (reduceMotion) {
                            fadeIn(tween(200)) togetherWith fadeOut(tween(200))
                        } else {
                            (slideInHorizontally(tween(380, easing = Emphasized)) { it / 6 * dir } + fadeIn(tween(320, delayMillis = 40)) +
                                scaleIn(tween(380, easing = Emphasized), initialScale = 0.96f)) togetherWith
                                (slideOutHorizontally(tween(300, easing = Emphasized)) { -it / 10 * dir } + fadeOut(tween(160)) +
                                    scaleOut(tween(300, easing = Emphasized), targetScale = 0.98f))
                        }
                    },
                    label = "screens",
                ) { screen ->
                    ScreenContent(vm, screen, settings, link, devices, apps)
                }
                val tab = when (vm.screen) {
                    Screen.REMOTE -> Tab.REMOTE; Screen.TOUCH -> Tab.TOUCH; Screen.NUM -> if (link.isIr) null else Tab.NUM
                    Screen.APPS -> Tab.APPS; else -> null
                }
                if (tab != null) {
                    BottomNav(tab) { t ->
                        vm.tab(when (t) { Tab.REMOTE -> Screen.REMOTE; Tab.TOUCH -> Screen.TOUCH; Tab.NUM -> Screen.NUM; Tab.APPS -> Screen.APPS })
                    }
                }
            }
            ToastHost(vm.toast, vm.toastVisible, Modifier.align(Alignment.TopCenter).systemBarsPadding())
        }
    }
}

@Composable
private fun ScreenContent(
    vm: RemoViewModel,
    screen: Screen,
    settings: app.remo.tv.data.Settings,
    link: app.remo.tv.net.Link,
    devices: List<app.remo.tv.data.TvDevice>,
    apps: List<app.remo.tv.net.TvApp>,
) {
    val context = LocalContext.current
    val toScan = { vm.go(Screen.SCAN) }
    val toSettings = { vm.go(Screen.SETTINGS) }
    when (screen) {
        Screen.CAST -> app.remo.tv.ui.screens.CastScreen(vm, link, onBack = { vm.back() }, onDiscover = { vm.go(Screen.DISCOVER) })
        Screen.DISCOVER -> app.remo.tv.ui.screens.DiscoverScreen(
            settings,
            onBack = { vm.back() },
            onOpen = { art ->
                when (art) {
                    app.remo.tv.ui.screens.Art.REMOTE -> vm.tab(if (link.isIr) Screen.IR else Screen.REMOTE)
                    app.remo.tv.ui.screens.Art.TOUCH -> vm.tab(Screen.TOUCH)
                    app.remo.tv.ui.screens.Art.TEXT -> vm.go(Screen.KBD)
                    app.remo.tv.ui.screens.Art.APPS -> vm.tab(Screen.APPS)
                    app.remo.tv.ui.screens.Art.CAST -> vm.go(Screen.CAST)
                    app.remo.tv.ui.screens.Art.LANG -> vm.go(Screen.LANGUAGE)
                    else -> Unit
                }
            },
            onResetTips = {
                vm.updateSettings { it.copy(dismissedTips = emptySet(), tipsEnabled = true) }
                vm.showToast(app.remo.tv.util.tr("Подсказки снова включены"))
            },
        )
        Screen.LANGUAGE -> LanguageScreen(
            current = settings.language ?: app.remo.tv.util.I18n.code,
            onBack = if (vm.stack.size > 1) ({ app.remo.tv.util.I18n.set(settings.language ?: app.remo.tv.util.I18n.code); vm.back(); Unit }) else null,
            onPreview = { vm.previewLanguage(it) },
            onConfirm = { vm.chooseLanguage(it, fromSettings = vm.stack.size > 1) },
        )
        Screen.ONBOARDING -> OnboardingScreen { notif ->
            vm.updateSettings { it.copy(notificationRemote = notif) }
            vm.finishOnboarding()
        }
        Screen.SCAN -> ScanScreen(vm, if (vm.stack.size > 1) ({ vm.back(); Unit }) else null)
        Screen.PAIR -> PairScreen(vm, link, onBack = { vm.back() }, onUseIr = { vm.useIr() })
        Screen.REMOTE -> RemoteScreen(vm, link, settings, toScan, toSettings, onUseIr = { vm.useIr() }) { vm.go(Screen.KBD) }
        Screen.TOUCH -> TouchScreen(vm, link, settings, toScan, toSettings)
        Screen.NUM -> NumScreen(vm, link, settings, toScan, toSettings)
        Screen.KBD -> KeyboardScreen(vm, link, settings) { vm.back() }
        Screen.APPS -> AppsScreen(vm, link, settings, apps, toScan, toSettings)
        Screen.IR -> IrScreen(
            vm, link, settings, vm.irFlash, toScan, toSettings,
            onNumbers = { vm.go(Screen.NUM) }, onWifi = { vm.reset(Screen.SCAN) },
        )
        Screen.SETTINGS -> SettingsScreen(
            vm, settings, devices, link, onBack = { vm.back() }, onAddTv = toScan,
            onNotificationToggle = { on ->
                if (on && Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    (context as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
                }
            },
        )
        Screen.ERROR -> ErrorScreen(
            vm, vm.errorKind, vm.errorDetail, link,
            onBack = { vm.back() },
            onOpenWifi = {
                val i = if (Build.VERSION.SDK_INT >= 29) Intent(AndroidSettings.Panel.ACTION_WIFI) else Intent(AndroidSettings.ACTION_WIFI_SETTINGS)
                runCatching { context.startActivity(i) }
            },
            onScan = { vm.reset(Screen.SCAN) },
            onPairAgain = {
                val d = link.device
                if (d == null) vm.reset(Screen.SCAN) else {
                    vm.pick(d)
                    if (vm.errorKind == ErrorKind.LOST && d.mac != null) vm.sendKey(Keys.POWER, repeat = false)
                }
            },
            onIr = { vm.useIr() },
            onManualIp = { vm.addManualIp(it) },
        )
    }
}
