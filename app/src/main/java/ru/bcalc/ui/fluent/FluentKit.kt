package ru.bcalc.ui.fluent

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.microsoft.fluentui.theme.FluentTheme
import com.microsoft.fluentui.theme.ThemeMode
import com.microsoft.fluentui.theme.token.AliasTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandBackgroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.BrandForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.ErrorAndStatusColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralBackgroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralForegroundColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.NeutralStrokeColorTokens
import com.microsoft.fluentui.theme.token.FluentAliasTokens.TypographyTokens
import com.microsoft.fluentui.theme.token.FluentIcon
import com.microsoft.fluentui.theme.token.Icon
import com.microsoft.fluentui.theme.token.StateBrush
import com.microsoft.fluentui.theme.token.controlTokens.AppBarSize
import com.microsoft.fluentui.theme.token.controlTokens.CardType
import com.microsoft.fluentui.theme.token.controlTokens.PillSwitchInfo
import com.microsoft.fluentui.theme.token.controlTokens.PillSwitchTokens
import com.microsoft.fluentui.theme.token.controlTokens.TextFieldInfo
import com.microsoft.fluentui.theme.token.controlTokens.TextFieldTokens
import com.microsoft.fluentui.tokenized.AppBar
import com.microsoft.fluentui.tokenized.controls.BasicCard
import com.microsoft.fluentui.tokenized.controls.Label
import com.microsoft.fluentui.tokenized.controls.TextField
import com.microsoft.fluentui.tokenized.segmentedcontrols.PillMetaData
import com.microsoft.fluentui.tokenized.segmentedcontrols.PillSwitch
import ru.bcalc.ui.IconSwap

/**
 * Тема Fluent 2: токены библиотеки Microsoft Fluent UI и светлый/тёмный режим из настроек. Цвет бренда —
 * акцентный цвет телефона (Android 12+, как динамические цвета в Material-стиле), на старых версиях —
 * стандартный синий Fluent. Внутри — MaterialTheme с цветами Fluent для того, чего в Fluent UI нет: ползунок,
 * выделение текста, рябь нажатия.
 */
@Composable
fun ZbFluentTheme(dark: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    // Палитра обоев меняется вместе с конфигурацией — по ней и пересчитываем
    val configuration = LocalConfiguration.current
    val tokens = remember(context, configuration) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) systemBrandTokens(context) else null
    }
    FluentTheme(aliasTokens = tokens, themeMode = if (dark) ThemeMode.Dark else ThemeMode.Light) {
        val base = if (dark) darkColorScheme() else lightColorScheme()
        val scheme = base.copy(
            primary = Fl.brandBackground,
            onPrimary = Fl.onBrand,
            secondaryContainer = Fl.selected,
            background = Fl.canvas,
            surface = Fl.card,
            onSurface = Fl.fg1,
            onSurfaceVariant = Fl.fg2,
            outline = Fl.stroke1,
            outlineVariant = Fl.stroke2,
        )
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/**
 * Шкала бренда Fluent (16 оттенков, Color10…Color160) из акцентной палитры системы (system_accent1, тона Material
 * You). Оттенки подбираются по светлоте L* исходной синей шкалы Fluent, поэтому библиотека сочетает их так же,
 * как свои: кнопки, переключатели, подсветка и контраст текста остаются как у стандартной темы.
 */
@RequiresApi(Build.VERSION_CODES.S)
private fun systemBrandTokens(context: Context): AliasTokens {
    // Тон Material You (= светлота L*) → цвет системной палитры
    val palette = listOf(
        100f to android.R.color.system_accent1_0,
        99f to android.R.color.system_accent1_10,
        95f to android.R.color.system_accent1_50,
        90f to android.R.color.system_accent1_100,
        80f to android.R.color.system_accent1_200,
        70f to android.R.color.system_accent1_300,
        60f to android.R.color.system_accent1_400,
        50f to android.R.color.system_accent1_500,
        40f to android.R.color.system_accent1_600,
        30f to android.R.color.system_accent1_700,
        20f to android.R.color.system_accent1_800,
        10f to android.R.color.system_accent1_900,
        0f to android.R.color.system_accent1_1000,
    ).map { (tone, id) -> tone to Color(context.getColor(id)) }

    fun colorAt(tone: Float): Color {
        val upper = palette.last { it.first >= tone }
        val lower = palette.first { it.first <= tone }
        if (upper.first == lower.first) return upper.second
        return lerp(lower.second, upper.second, (tone - lower.first) / (upper.first - lower.first))
    }

    return AliasTokens().apply {
        BrandColorTokens.values().forEachIndexed { i, token -> brandColor[token] = colorAt(FLUENT_BRAND_TONES[i]) }
    }
}

/** Светлота L* оттенков стандартной шкалы бренда Fluent (от #061724 до #EBF3FC). */
private val FLUENT_BRAND_TONES = floatArrayOf(
    7.0f, 12.9f, 18.0f, 23.7f, 29.1f, 34.7f, 39.2f, 44.9f,
    54.8f, 63.7f, 68.3f, 72.6f, 78.3f, 84.3f, 89.7f, 95.5f,
)

/** Цвета и шрифты Fluent 2 из токенов библиотеки — короткие имена для экранов. */
internal object Fl {
    val canvas: Color @Composable get() = FluentTheme.aliasTokens.neutralBackgroundColor[NeutralBackgroundColorTokens.CanvasBackground].value()
    val card: Color @Composable get() = FluentTheme.aliasTokens.neutralBackgroundColor[NeutralBackgroundColorTokens.Background2].value()
    val appBar: Color @Composable get() = FluentTheme.aliasTokens.neutralBackgroundColor[NeutralBackgroundColorTokens.Background3].value()
    val selected: Color @Composable get() = FluentTheme.aliasTokens.neutralBackgroundColor[NeutralBackgroundColorTokens.Background2Selected].value()
    val fg1: Color @Composable get() = FluentTheme.aliasTokens.neutralForegroundColor[NeutralForegroundColorTokens.Foreground1].value()
    val fg2: Color @Composable get() = FluentTheme.aliasTokens.neutralForegroundColor[NeutralForegroundColorTokens.Foreground2].value()
    val fg3: Color @Composable get() = FluentTheme.aliasTokens.neutralForegroundColor[NeutralForegroundColorTokens.Foreground3].value()
    val fgDisabled: Color @Composable get() = FluentTheme.aliasTokens.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundDisable1].value()
    val onBrand: Color @Composable get() = FluentTheme.aliasTokens.neutralForegroundColor[NeutralForegroundColorTokens.ForegroundOnColor].value()
    val stroke1: Color @Composable get() = FluentTheme.aliasTokens.neutralStrokeColor[NeutralStrokeColorTokens.Stroke1].value()
    val stroke2: Color @Composable get() = FluentTheme.aliasTokens.neutralStrokeColor[NeutralStrokeColorTokens.Stroke2].value()
    val brand: Color @Composable get() = FluentTheme.aliasTokens.brandForegroundColor[BrandForegroundColorTokens.BrandForeground1].value()
    val brandBackground: Color @Composable get() = FluentTheme.aliasTokens.brandBackgroundColor[BrandBackgroundColorTokens.BrandBackground1].value()
    val brandTint: Color @Composable get() = FluentTheme.aliasTokens.brandBackgroundColor[BrandBackgroundColorTokens.BrandBackgroundTint].value()
    val onBrandTint: Color @Composable get() = FluentTheme.aliasTokens.brandForegroundColor[BrandForegroundColorTokens.BrandForegroundTint].value()
    val dangerBackground: Color @Composable get() = FluentTheme.aliasTokens.errorAndStatusColor[ErrorAndStatusColorTokens.DangerBackground1].value()
    val dangerForeground: Color @Composable get() = FluentTheme.aliasTokens.errorAndStatusColor[ErrorAndStatusColorTokens.DangerForeground1].value()

    @Composable
    fun type(token: TypographyTokens): TextStyle = FluentTheme.aliasTokens.typography[token]
}

/** Текст в стиле Fluent: шрифт из токенов, цвет — свой или основной. */
@Composable
internal fun FlText(
    text: String,
    token: TypographyTokens,
    modifier: Modifier = Modifier,
    color: Color = Fl.fg1,
    style: TextStyle? = null,
) = Label(text = text, textStyle = token, textColorOverride = color, style = style, modifier = modifier)

/** Шапка экрана — AppBar из Fluent UI с отступом под строку состояния (сам AppBar его не делает). */
@Composable
internal fun FlTopBar(
    title: String,
    navigationIcon: FluentIcon? = null,
    actions: @Composable (RowScope.() -> Unit)? = null,
) {
    Column(Modifier.background(Fl.appBar).statusBarsPadding()) {
        AppBar(
            title = title,
            appBarSize = AppBarSize.Medium,
            navigationIcon = navigationIcon,
            rightAccessoryView = actions,
        )
    }
}

/** Карточка Fluent (BasicCard) на всю ширину. */
@Composable
internal fun FlCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    BasicCard(modifier.fillMaxWidth(), cardType = CardType.Elevated) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/** Кнопка-значок без фона (как в шапках и списках Fluent 2). */
@Composable
internal fun FlIconButton(
    icon: ImageVector,
    description: String?,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = Fl.fg2,
    size: Dp = 20.dp,
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        // Смена значка (копировать → галочка) — растворение с масштабом
        val color by animateColorAsState(if (enabled) tint else Fl.fgDisabled, tween(200), label = "iconTint")
        IconSwap(icon) { Icon(it, contentDescription = null, modifier = Modifier.size(size), tint = color) }
    }
}

/**
 * Поле ввода Fluent UI без своего фона и боковых отступов — чтобы лежать внутри карточки.
 * Без кнопки очистки: она сбрасывала бы поле в пустую строку.
 */
@Composable
internal fun FlTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    suffix: String? = null,
    assistiveText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions(),
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        assistiveText = assistiveText,
        trailingAccessoryText = suffix,
        trailingAccessoryIcon = null,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textFieldContentDescription = label,
        textFieldTokens = remember { InCardTextFieldTokens() },
    )
}

private class InCardTextFieldTokens : TextFieldTokens() {
    @Composable
    override fun backgroundBrush(textFieldInfo: TextFieldInfo): Brush = SolidColor(Color.Transparent)

    @Composable
    override fun textAreaBackgroundBrush(textFieldInfo: TextFieldInfo): StateBrush =
        StateBrush(rest = SolidColor(Color.Transparent), disabled = SolidColor(Color.Transparent))

    @Composable
    override fun leftRightPadding(textFieldInfo: TextFieldInfo): PaddingValues = PaddingValues(0.dp)
}

/** Переключатель из нескольких вариантов — PillSwitch из Fluent UI. */
@Composable
internal fun FlSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = options.mapIndexed { index, text -> PillMetaData(text = text, onClick = { onSelect(index) }) }
    PillSwitch(
        items.toMutableList(),
        modifier = modifier,
        selectedIndex = selectedIndex,
        pillSwitchTokens = remember { FlushPillSwitchTokens() },
    )
}

/** Без внешних отступов PillSwitch (по 16 dp с каждой стороны) — переключатель встаёт вровень с полями карточки. */
private class FlushPillSwitchTokens : PillSwitchTokens() {
    @Composable
    override fun pillSwitchRowPadding(pillSwitchInfo: PillSwitchInfo): Dp = 0.dp
}

/**
 * Ползунок в духе Fluent 2: тонкая дорожка и круглый бегунок с точкой цвета бренда. Своего ползунка в Fluent UI
 * Android нет, поэтому это Slider из Material 3 со своими дорожкой и бегунком. Значение привязывается к шагу
 * через [steps], как у обычного Slider; деления не рисуются.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FlSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
) {
    val brand = Fl.brandBackground
    val rail = Fl.stroke1
    val knob = Fl.card
    val interaction = remember { MutableInteractionSource() }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        interactionSource = interaction,
        thumb = {
            Box(
                Modifier
                    .size(20.dp)
                    .shadow(2.dp, CircleShape)
                    .background(knob, CircleShape)
                    .padding(4.dp)
                    .background(brand, CircleShape),
            )
        },
        track = { state ->
            val range = state.valueRange.endInclusive - state.valueRange.start
            val fraction = if (range > 0f) ((state.value - state.valueRange.start) / range).coerceIn(0f, 1f) else 0f
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val y = size.height / 2
                drawLine(rail, Offset(0f, y), Offset(size.width, y), strokeWidth = size.height, cap = StrokeCap.Round)
                if (fraction > 0f) {
                    drawLine(brand, Offset(0f, y), Offset(size.width * fraction, y), strokeWidth = size.height, cap = StrokeCap.Round)
                }
            }
        },
    )
}

/** Шеврон сворачиваемого блока: поворачивается на 180° при раскрытии. */
@Composable
internal fun FlChevron(expanded: Boolean) {
    val angle by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "chevron")
    Icon(
        FluentIcons.ChevronDown,
        contentDescription = null,
        modifier = Modifier
            .padding(8.dp)
            .size(20.dp)
            .rotate(angle),
        tint = Fl.fg2,
    )
}
