package com.slopstack.dropslop

import android.graphics.Color
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.isCrossWindowBlurEnabled
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt

private const val GLASS_BLUR_PX = 120
private const val GLASS_TINT_ALPHA = 0.74f
private const val SOLID_FALLBACK_ALPHA = 0.97f
private const val WINDOW_MARGIN_DP = 12
private const val WINDOW_MAX_WIDTH_DP = 520
private const val WINDOW_CORNER_DP = 28

private const val GLASS_RIM_AGSL = """
    uniform float2 resolution;
    layout(color) uniform half4 topColor;
    layout(color) uniform half4 bottomColor;
    half4 main(float2 coord) {
        float2 uv = coord / max(resolution, float2(1.0));
        float diag = clamp(uv.x * 0.35 + uv.y * 0.65, 0.0, 1.0);
        return mix(topColor, bottomColor, half(diag));
    }
"""

class DropSlopActivity : ComponentActivity() {
    private lateinit var clipboard: SystemClipboard
    private lateinit var lastCopiedTextStore: LastCopiedTextStore
    private var windowOffsetX = 0
    private var windowOffsetY = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)

        val density = resources.displayMetrics.density
        windowOffsetX = savedInstanceState?.getInt(KEY_WINDOW_X, 0) ?: 0
        windowOffsetY = savedInstanceState?.getInt(KEY_WINDOW_Y, (WINDOW_MARGIN_DP * density).roundToInt())
            ?: (WINDOW_MARGIN_DP * density).roundToInt()

        clipboard = SystemClipboard(this)
        lastCopiedTextStore = LastCopiedTextStore(this)

        setContent {
            DropSlopTheme {
                val blurEnabled = LocalWindowInfo.current.isCrossWindowBlurEnabled
                val tintColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                    alpha = if (blurEnabled) GLASS_TINT_ALPHA else SOLID_FALLBACK_ALPHA,
                )

                LaunchedEffect(blurEnabled, tintColor) {
                    applyGlassWindowStyle(blurEnabled, tintColor.toArgb())
                }

                var visible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { visible = true }

                fun dismissWithSpring() {
                    visible = false
                    window.decorView.postDelayed({ finish() }, EXIT_ANIMATION_MS)
                }

                CapturedAnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        scaleIn(
                            initialScale = 0.94f,
                            transformOrigin = TransformOrigin(0.5f, 0f),
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        ),
                    exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                        scaleOut(
                            targetScale = 0.96f,
                            transformOrigin = TransformOrigin(0.5f, 0f),
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        ),
                ) {
                    DropSlopPopup(
                        lastCopiedText = lastCopiedTextStore.read(),
                        onCopy = ::copy,
                        onCopyAndReturn = { command ->
                            copy(command)
                            window.decorView.postDelayed({ dismissWithSpring() }, EXIT_CONFIRMATION_MS)
                        },
                        onDismiss = ::dismissWithSpring,
                        onDragWindow = ::moveFloatingWindow,
                        localizedGlassHost = true,
                    )
                }
            }
        }

        configureFloatingWindowLayout()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_WINDOW_X, windowOffsetX)
        outState.putInt(KEY_WINDOW_Y, windowOffsetY)
    }

    private fun configureFloatingWindowLayout() {
        val density = resources.displayMetrics.density
        val maxWidthPx = (WINDOW_MAX_WIDTH_DP * density).roundToInt()
        val availableWidthPx = resources.displayMetrics.widthPixels - (2 * WINDOW_MARGIN_DP * density).roundToInt()
        window.attributes = window.attributes.apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            width = min(maxWidthPx, availableWidthPx.coerceAtLeast(1))
            height = WindowManager.LayoutParams.WRAP_CONTENT
            x = windowOffsetX
            y = windowOffsetY
            flags = flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
        }
    }

    private fun applyGlassWindowStyle(blurEnabled: Boolean, tintArgb: Int) {
        val density = resources.displayMetrics.density
        window.setBackgroundBlurRadius(if (blurEnabled) GLASS_BLUR_PX else 0)
        window.setBackgroundDrawable(
            GradientDrawable().apply {
                cornerRadius = WINDOW_CORNER_DP * density
                setColor(tintArgb)
            },
        )
    }

    private fun moveFloatingWindow(dx: Float, dy: Float) {
        val visibleFrame = Rect()
        window.decorView.getWindowVisibleDisplayFrame(visibleFrame)
        val decorWidth = window.decorView.width
        val decorHeight = window.decorView.height
        val density = resources.displayMetrics.density
        val marginPx = (WINDOW_MARGIN_DP * density).roundToInt()

        val maxAbsX = (((visibleFrame.width() - decorWidth) / 2) - marginPx).coerceAtLeast(0)
        val maxY = (visibleFrame.height() - decorHeight - marginPx).coerceAtLeast(marginPx)

        windowOffsetX = (windowOffsetX + dx.roundToInt()).coerceIn(-maxAbsX, maxAbsX)
        windowOffsetY = (windowOffsetY + dy.roundToInt()).coerceIn(marginPx, maxY)

        window.attributes = window.attributes.apply {
            x = windowOffsetX
            y = windowOffsetY
        }
    }

    private fun copy(command: ClipboardCommand.Copy) {
        clipboard.execute(command)
        lastCopiedTextStore.save(command.text)
    }

    private companion object {
        const val EXIT_CONFIRMATION_MS = 100L
        const val EXIT_ANIMATION_MS = 140L
        const val KEY_WINDOW_X = "window_x"
        const val KEY_WINDOW_Y = "window_y"
    }
}

private val BaseFlexVariation = FontVariation.Settings(
    FontVariation.Setting("ROND", 100f),
)

private fun googleSansFlex(weight: FontWeight): Font = Font(
    resId = R.font.google_sans_flex,
    weight = weight,
    variationSettings = BaseFlexVariation.merge(FontVariation.weight(weight.weight)),
)

private val GoogleSansFlex = FontFamily(
    googleSansFlex(FontWeight.Normal),
    googleSansFlex(FontWeight.Medium),
    googleSansFlex(FontWeight.SemiBold),
    googleSansFlex(FontWeight.Bold),
)

private val DropSlopTypography = Typography(GoogleSansFlex)

@Composable
private fun DropSlopTheme(content: @Composable () -> Unit) {
    // minSdk = 37, so wallpaper-derived dynamic color is always available.
    val context = LocalContext.current
    val colorScheme = if (isSystemInDarkTheme()) {
        dynamicDarkColorScheme(context)
    } else {
        dynamicLightColorScheme(context)
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = DropSlopTypography,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}

private enum class StatusSlot {
    Empty,
    Copied,
    Restore,
}

@Composable
fun DropSlopPopup(
    lastCopiedText: String? = null,
    onCopy: (ClipboardCommand.Copy) -> Unit,
    onCopyAndReturn: (ClipboardCommand.Copy) -> Unit,
    onDismiss: () -> Unit,
    onDragWindow: ((dx: Float, dy: Float) -> Unit)? = null,
    localizedGlassHost: Boolean = false,
) {
    val textFieldState = rememberTextFieldState()
    var copiedText by rememberSaveable { mutableStateOf<String?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var popupSize by remember { mutableStateOf(IntSize.Zero) }
    var offsetX by rememberSaveable { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val editorScrollState = rememberScrollState()
    val currentText = textFieldState.text.toString()
    val command = DropSlopActions.copyCommandFor(currentText)
    val copied = copiedText != null && currentText == copiedText
    val copyInteractionSource = remember { MutableInteractionSource() }
    val copyAndReturnInteractionSource = remember { MutableInteractionSource() }

    LaunchedEffect(currentText) {
        if (copiedText != null && currentText != copiedText) {
            copiedText = null
        }
    }

    fun clampOffsetX(raw: Float): Float {
        if (viewportSize == IntSize.Zero || popupSize == IntSize.Zero) return raw
        val maxAbsX = ((viewportSize.width - popupSize.width) / 2f).coerceAtLeast(0f)
        return raw.coerceIn(-maxAbsX, maxAbsX)
    }

    fun clampOffsetY(raw: Float): Float {
        if (viewportSize == IntSize.Zero || popupSize == IntSize.Zero) return raw
        val maxY = (viewportSize.height - popupSize.height).coerceAtLeast(0).toFloat()
        return raw.coerceIn(0f, maxY)
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    BackHandler(onBack = onDismiss)

    val handleWidth by animateDpAsState(
        targetValue = if (isDragging) 48.dp else 36.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "drag_handle_width",
    )
    val handleColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "drag_handle_color",
    )
    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.012f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "drag_card_scale",
    )
    val cardShadow by animateDpAsState(
        targetValue = when {
            localizedGlassHost -> 0.dp
            isDragging -> 18.dp
            else -> 12.dp
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "drag_card_shadow",
    )

    val rimTopColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "glass_rim_top",
    )
    val rimBottomColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val glassRimBrush = remember(rimTopColor, rimBottomColor) {
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader = RuntimeShader(GLASS_RIM_AGSL).apply {
                setFloatUniform("resolution", size.width, size.height)
                setColorUniform("topColor", rimTopColor.toArgb())
                setColorUniform("bottomColor", rimBottomColor.toArgb())
            }
        }
    }

    val cardShape = MaterialTheme.shapes.extraLarge
    val actionHeight = ButtonDefaults.ExtraSmallContainerHeight
    val actionContentPadding = ButtonDefaults.contentPaddingFor(actionHeight)

    val cardContent: @Composable (Modifier) -> Unit = { containerModifier ->
        Surface(
            modifier = containerModifier
                .graphicsLayer {
                    scaleX = dragScale
                    scaleY = dragScale
                }
                .border(width = 1.dp, brush = glassRimBrush, shape = cardShape)
                .pointerInput(onDragWindow) {
                    detectDragGestures(
                        onDragStart = { isDragging = true },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (onDragWindow != null) {
                                onDragWindow(dragAmount.x, dragAmount.y)
                            } else {
                                offsetX = clampOffsetX(offsetX + dragAmount.x)
                                offsetY = clampOffsetY(offsetY + dragAmount.y)
                            }
                        },
                    )
                }
                .testTag("drop_slop_popup"),
            color = if (localizedGlassHost) {
                ComposeColor.Transparent
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SOLID_FALLBACK_ALPHA)
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = cardShape,
            shadowElevation = cardShadow,
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 10.dp,
                    end = 10.dp,
                    top = 6.dp,
                    bottom = 8.dp,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .testTag("drop_slop_drag_handle"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(handleWidth)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(handleColor),
                    )
                }
                val editorShape = MaterialTheme.shapes.large
                TextField(
                    state = textFieldState,
                    scrollState = editorScrollState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(editorShape)
                        .blur {
                            val topBlur = if (editorScrollState.canScrollBackward) 5.dp else 0.dp
                            val bottomBlur = if (editorScrollState.canScrollForward) 5.dp else 0.dp
                            blurRadiusSpec = if (topBlur > 0.dp || bottomBlur > 0.dp) {
                                BlurRadiusSpec.verticalGradient(
                                    stops = listOf(
                                        BlurStop(0.00f, topBlur),
                                        BlurStop(0.10f, 0.dp),
                                        BlurStop(0.90f, 0.dp),
                                        BlurStop(1.00f, bottomBlur),
                                    ),
                                )
                            } else {
                                BlurRadiusSpec.uniform(0.dp)
                            }
                            edgeTreatment = BlurredEdgeTreatment(editorShape)
                        }
                        .focusRequester(focusRequester)
                        .testTag("drop_slop_editor"),
                    placeholder = { Text("Speak or type") },
                    lineLimits = TextFieldLineLimits.MultiLine(
                        minHeightInLines = 4,
                        maxHeightInLines = 8,
                    ),
                    shape = editorShape,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                            alpha = if (localizedGlassHost) 0.72f else 1f,
                        ),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                            alpha = if (localizedGlassHost) 0.72f else 1f,
                        ),
                        focusedIndicatorColor = ComposeColor.Transparent,
                        unfocusedIndicatorColor = ComposeColor.Transparent,
                    ),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        modifier = Modifier
                            .size(IconButtonDefaults.extraSmallContainerSize())
                            .testTag("close"),
                        shapes = IconButtonDefaults.shapes(),
                        onClick = onDismiss,
                    ) {
                        Icon(
                            imageVector = CloseIcon,
                            contentDescription = "Close",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    val statusSlot = when {
                        copied -> StatusSlot.Copied
                        lastCopiedText != null && currentText.isBlank() -> StatusSlot.Restore
                        else -> StatusSlot.Empty
                    }
                    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        AnimatedContent(
                            targetState = statusSlot,
                            transitionSpec = {
                                (fadeIn(effectsSpec) + scaleIn(initialScale = 0.92f, animationSpec = spatialSpec))
                                    .togetherWith(
                                        fadeOut(effectsSpec) + scaleOut(targetScale = 0.92f, animationSpec = spatialSpec),
                                    )
                            },
                            label = "status_slot",
                        ) { slot ->
                            when (slot) {
                                StatusSlot.Copied -> Text(
                                    text = "Copied",
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.secondary,
                                    maxLines = 1,
                                )
                                StatusSlot.Restore -> if (lastCopiedText != null) {
                                    OutlinedButton(
                                        modifier = Modifier
                                            .heightIn(min = actionHeight)
                                            .testTag("restore_last_copy"),
                                        shapes = ButtonDefaults.shapes(),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        onClick = {
                                            textFieldState.setTextAndPlaceCursorAtEnd(lastCopiedText)
                                            focusRequester.requestFocus()
                                            keyboardController?.show()
                                        },
                                    ) {
                                        Text("Restore", maxLines = 1)
                                    }
                                }
                                StatusSlot.Empty -> Spacer(Modifier.height(actionHeight))
                            }
                        }
                    }
                    ButtonGroup(
                        overflowIndicator = { menuState ->
                            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                        },
                        horizontalArrangement = Arrangement.spacedBy(
                            ButtonGroupDefaults.ConnectedSpaceBetween,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        customItem(
                            buttonGroupContent = {
                                FilledTonalButton(
                                    modifier = Modifier
                                        .animateWidth(copyInteractionSource)
                                        .heightIn(min = actionHeight)
                                        .testTag("copy"),
                                    enabled = command != null,
                                    shapes = ButtonShapes(
                                        shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                        pressedShape = ButtonGroupDefaults.connectedLeadingButtonPressShape,
                                    ),
                                    contentPadding = actionContentPadding,
                                    interactionSource = copyInteractionSource,
                                    onClick = {
                                        command?.let { cmd ->
                                            onCopy(cmd)
                                            copiedText = cmd.text
                                        }
                                    },
                                ) {
                                    Text(
                                        text = "Copy",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Visible,
                                    )
                                }
                            },
                            menuContent = { menuState ->
                                DropdownMenuItem(
                                    text = { Text("Copy") },
                                    enabled = command != null,
                                    onClick = {
                                        menuState.dismiss()
                                        command?.let { cmd ->
                                            onCopy(cmd)
                                            copiedText = cmd.text
                                        }
                                    },
                                )
                            },
                        )
                        customItem(
                            buttonGroupContent = {
                                Button(
                                    modifier = Modifier
                                        .animateWidth(copyAndReturnInteractionSource)
                                        .heightIn(min = actionHeight)
                                        .testTag("copy_and_return"),
                                    enabled = command != null,
                                    shapes = ButtonShapes(
                                        shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                        pressedShape = ButtonGroupDefaults.connectedTrailingButtonPressShape,
                                    ),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    contentPadding = actionContentPadding,
                                    interactionSource = copyAndReturnInteractionSource,
                                    onClick = {
                                        command?.let { cmd ->
                                            onCopyAndReturn(cmd)
                                            copiedText = cmd.text
                                        }
                                    },
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Copy & return",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Visible,
                                        )
                                        Icon(
                                            imageVector = ArrowForwardIcon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            },
                            menuContent = { menuState ->
                                DropdownMenuItem(
                                    text = { Text("Copy & return") },
                                    enabled = command != null,
                                    onClick = {
                                        menuState.dismiss()
                                        command?.let { cmd ->
                                            onCopyAndReturn(cmd)
                                            copiedText = cmd.text
                                        }
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    if (localizedGlassHost) {
        cardContent(Modifier.fillMaxWidth())
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ComposeColor.Transparent)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(8.dp)
                .onSizeChanged { viewportSize = it }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            cardContent(
                Modifier
                    .offset {
                        IntOffset(
                            x = clampOffsetX(offsetX).roundToInt(),
                            y = clampOffsetY(offsetY).roundToInt(),
                        )
                    }
                    .onSizeChanged { popupSize = it }
                    .fillMaxWidth()
                    .widthIn(max = WINDOW_MAX_WIDTH_DP.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            )
        }
    }
}

private val CloseIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Close",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(ComposeColor.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(18.3f, 5.71f)
            arcTo(0.996f, 0.996f, 0f, false, false, 16.89f, 5.71f)
            lineTo(12f, 10.59f)
            lineTo(7.11f, 5.7f)
            arcTo(0.996f, 0.996f, 0f, false, false, 5.7f, 7.11f)
            lineTo(10.59f, 12f)
            lineTo(5.7f, 16.89f)
            arcTo(0.996f, 0.996f, 0f, false, false, 7.11f, 18.3f)
            lineTo(12f, 13.41f)
            lineTo(16.89f, 18.3f)
            arcTo(0.996f, 0.996f, 0f, false, false, 18.3f, 16.89f)
            lineTo(13.41f, 12f)
            lineTo(18.3f, 7.11f)
            arcTo(0.996f, 0.996f, 0f, false, false, 18.3f, 5.71f)
            close()
        }
    }.build()
}

private val ArrowForwardIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ArrowForward",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(ComposeColor.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero,
        ) {
            moveTo(5f, 13f)
            horizontalLineToRelative(11.17f)
            lineToRelative(-4.88f, 4.88f)
            curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0f, 1.42f)
            curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0f)
            lineToRelative(6.59f, -6.59f)
            curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0f, -1.41f)
            lineToRelative(-6.58f, -6.6f)
            curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0f)
            curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0f, 1.41f)
            lineTo(16.17f, 11f)
            horizontalLineTo(5f)
            curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f)
            reflectiveCurveToRelative(0.45f, 1f, 1f, 1f)
            close()
        }
    }.build()
}
