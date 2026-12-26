package com.example.lousa.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ChispaApplication
import com.example.MainActivity
import com.example.lousa.data.LousaSupabaseRepository
import com.example.lousa.state.LousaViewModel
import com.example.lousa.ui.LousaInteractiveSheetContent
import com.example.ui.theme.ChispaTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.roundToInt

/**
 * Overlay flutuante independente para o modal da Lousa 2D (SYSTEM_ALERT_WINDOW).
 *
 * Para registrar no AndroidManifest.xml (quando autorizar editar arquivos existentes):
 * ```xml
 * <service
 *     android:name=".lousa.overlay.LousaFloatingOverlayService"
 *     android:exported="false"
 *     android:foregroundServiceType="specialUse">
 *     <property
 *         android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
 *         android:value="Floating 2D Lousa and Tasks overlay requested by the user." />
 * </service>
 * ```
 */
class LousaFloatingOverlayService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val _viewModelStore = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = _viewModelStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var lousaViewModel: LousaViewModel

    private var dockView: ComposeView? = null
    private var dockParams: WindowManager.LayoutParams? = null
    private var sheetView: ComposeView? = null
    private val _sheetVisible = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val app = application as ChispaApplication
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        lousaViewModel = LousaViewModel(LousaSupabaseRepository(app.preferencesStore))

        ensureChannel()
        startForegroundSafe()
        if (canDrawOverlays(this)) {
            showDock()
        } else {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        removeSheet()
        removeDock()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        _viewModelStore.clear()
        super.onDestroy()
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun showDock() {
        if (dockView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 240
        }
        dockParams = params

        val view = ComposeView(this).apply {
            attachOwners(this)
            setContent {
                val sheetOpen by _sheetVisible.collectAsStateWithLifecycle()
                ChispaTheme {
                    LousaOverlayDockPill(
                        lousaActive = sheetOpen,
                        onOpenLousa = { toggleSheet() },
                        onOpenMainApp = {
                            startActivity(
                                Intent(this@LousaFloatingOverlayService, MainActivity::class.java)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                            )
                        },
                        onClose = { stopSelf() },
                        onDrag = { dx, dy ->
                            val lp = dockParams ?: return@LousaOverlayDockPill
                            lp.x = (lp.x - dx.roundToInt()).coerceAtLeast(0)
                            lp.y = (lp.y + dy.roundToInt()).coerceAtLeast(48)
                            runCatching { windowManager.updateViewLayout(this, lp) }
                        },
                    )
                }
            }
        }
        dockView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun toggleSheet() {
        if (_sheetVisible.value) {
            removeSheet()
        } else {
            showSheet()
        }
    }

    private fun showSheet() {
        if (sheetView != null) return
        _sheetVisible.value = true
        val dm = resources.displayMetrics
        val sheetHeight = (dm.heightPixels * 0.52f).roundToInt()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            sheetHeight,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val view = ComposeView(this).apply {
            attachOwners(this)
            setContent {
                val uiState by lousaViewModel.uiState.collectAsStateWithLifecycle()
                ChispaTheme {
                    Surface(
                        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                        color = Color(0xFF0F1722),
                        border = BorderStroke(1.dp, Color(0xFF14B8A6).copy(alpha = 0.35f)),
                        shadowElevation = 18.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        LousaInteractiveSheetContent(
                            state = uiState,
                            onClose = { removeSheet() },
                            onEraseMove = { x, y -> lousaViewModel.onEraseMove(x, y) },
                            onEraseEnd = { lousaViewModel.onEraseGestureEnd() },
                            onMoveFurniture = { id, x, y -> lousaViewModel.onMoveFurniture(id, x, y) },
                            onMoveFurnitureEnd = { id -> lousaViewModel.onMoveFurnitureEnd(id) },
                            onSelectFurniture = { id -> lousaViewModel.onSelectFurniture(id) },
                            onCreateQuickTask = { t -> lousaViewModel.createTaskAndRefresh(t) },
                            onToggleSettings = { lousaViewModel.toggleSettingsPanel() },
                            onChangeFurnitureCount = { c -> lousaViewModel.updateFurnitureCount(c) },
                            onApplyFurnitureCount = { lousaViewModel.applyFurnitureCountAndRebuild() },
                            onChangeStrictness = { s -> lousaViewModel.updateStrictness(s) },
                            onChangeMinArea = { r -> lousaViewModel.updateMinAreaToOrganize(r) },
                            onRefreshBoard = { lousaViewModel.loadBoard() },
                            onDismissBanner = { lousaViewModel.dismissBanner() },
                        )
                    }
                }
            }
        }
        sheetView = view
        runCatching { windowManager.addView(view, params) }
    }

    private fun removeSheet() {
        _sheetVisible.value = false
        sheetView?.let { runCatching { windowManager.removeView(it) } }
        sheetView = null
    }

    private fun removeDock() {
        dockView?.let { runCatching { windowManager.removeView(it) } }
        dockView = null
        dockParams = null
    }

    private fun attachOwners(view: ComposeView) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Chispa Lousa Overlay",
                NotificationManager.IMPORTANCE_LOW,
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun startForegroundSafe() {
        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, LousaFloatingOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("Chispa Lousa flutuante ativa")
            .setContentText("Toque no ícone Lousa para abrir o quadro 2D.")
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Fechar", stopIntent)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            }
        } else {
            runCatching { startForeground(NOTIFICATION_ID, notification) }
        }
    }

    companion object {
        private const val CHANNEL_ID = "chispa_lousa_overlay_channel"
        private const val NOTIFICATION_ID = 4402
        private const val ACTION_STOP = "com.example.lousa.overlay.STOP"

        fun canDrawOverlays(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, LousaFloatingOverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LousaFloatingOverlayService::class.java))
        }
    }
}

@Composable
private fun LousaOverlayDockPill(
    lousaActive: Boolean,
    onOpenLousa: () -> Unit,
    onOpenMainApp: () -> Unit,
    onClose: () -> Unit,
    onDrag: (Float, Float) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xEB0E1722),
        border = BorderStroke(1.dp, Color(0xFF14B8A6).copy(alpha = 0.55f)),
        shadowElevation = 12.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x, dragAmount.y)
                    }
                }
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            OverlayPillButton(Icons.Default.Mic, "Voz contínua IA", false, onOpenMainApp)
            OverlayPillButton(Icons.Default.ChatBubble, "Chat de tarefas", false, onOpenMainApp)
            OverlayPillButton(Icons.Default.Draw, "Lousa 2D", lousaActive, onOpenLousa)
            OverlayPillButton(Icons.Default.Checklist, "Lista de tarefas", false, onOpenMainApp)
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Fechar overlay",
                    tint = Color(0xFF94A3B8),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun OverlayPillButton(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .background(
                    color = if (active) Color(0xFF14B8A6) else Color.Transparent,
                    shape = CircleShape,
                ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
