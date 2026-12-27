package ru.bcalc.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.bcalc.domain.Conversion
import ru.bcalc.domain.FeeMode
import java.math.BigDecimal

// Общие анимации обоих стилей (Material и Fluent): длительности и движения одни и те же

internal const val MOTION_MS = 300

/** Появление и скрытие блока: раскрытие по высоте + проявление (блок комиссии, строки результата, ошибка). */
internal val ExpandIn: EnterTransition = expandVertically(tween(MOTION_MS)) + fadeIn(tween(MOTION_MS))
internal val ShrinkOut: ExitTransition = shrinkVertically(tween(MOTION_MS)) + fadeOut(tween(200))

/**
 * Смена ключа (направления конвертации) у того же элемента: он въезжает снизу ([fromBelow]) или сверху
 * с проявлением. Элемент не пересоздаётся — поле ввода не теряет фокус и курсор.
 */
internal fun Modifier.slideOnChange(key: Any?, fromBelow: Boolean): Modifier = composed {
    val offset = remember { Animatable(0f) }
    val alpha = remember { Animatable(1f) }
    var last by remember { mutableStateOf(key) }
    val distance = with(LocalDensity.current) { 16.dp.toPx() }
    LaunchedEffect(key) {
        if (key == last) return@LaunchedEffect
        last = key
        offset.snapTo(if (fromBelow) distance else -distance)
        alpha.snapTo(0f)
        launch { offset.animateTo(0f, tween(MOTION_MS, easing = FastOutSlowInEasing)) }
        alpha.animateTo(1f, tween(MOTION_MS))
    }
    graphicsLayer {
        translationY = offset.value
        this.alpha = alpha.value
    }
}

/** Вертикальная смена содержимого: новое въезжает снизу ([up]) или сверху, старое уходит в другую сторону. */
internal fun slideVertically(up: Boolean?, ms: Int = MOTION_MS): ContentTransform {
    if (up == null) return fadeIn(tween(ms)) togetherWith fadeOut(tween(ms / 2))
    val sign = if (up) 1 else -1
    return (slideInVertically(tween(ms, easing = FastOutSlowInEasing)) { sign * it / 2 } + fadeIn(tween(ms))) togetherWith
        (slideOutVertically(tween(ms, easing = FastOutSlowInEasing)) { -sign * it / 2 } + fadeOut(tween(ms / 2)))
}

/**
 * Число, которое «прокручивается» при изменении, как на табло: рост — снизу вверх, снижение — сверху вниз
 * ([rise] сравнивает старое и новое значение; null — просто растворение). Обрезается по своим границам.
 */
@Composable
internal fun <T> Rolling(
    value: T,
    modifier: Modifier = Modifier,
    rise: (old: T, new: T) -> Boolean? = { _, _ -> null },
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = value,
        modifier = modifier.clipToBounds(),
        transitionSpec = { slideVertically(rise(initialState, targetState), ms = 250) using SizeTransform(clip = false) },
        contentAlignment = Alignment.CenterStart,
        label = "rolling",
    ) { content(it) }
}

/** Смена значка (копировать → галочка, обновить → индикатор): растворение с лёгким масштабом. */
@Composable
internal fun <T> IconSwap(value: T, content: @Composable (T) -> Unit) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.6f)) togetherWith
                (fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.6f))
        },
        contentAlignment = Alignment.Center,
        label = "iconSwap",
    ) { content(it) }
}

/**
 * Сообщение, которое плавно появляется и исчезает. Пока блок скрывается, в нём остаётся последний текст,
 * а не пустота.
 */
@Composable
internal fun AnimatedMessage(message: String?, content: @Composable (String) -> Unit) {
    // Обычное поле, не состояние: запись при композиции не вызывает лишней перекомпозиции
    val last = remember { LastValue(message) }
    if (message != null) last.value = message
    AnimatedVisibility(visible = message != null, enter = ExpandIn, exit = ShrinkOut) {
        last.value?.let { content(it) }
    }
}

private class LastValue(var value: String?)

/** Курс вырос — true, снизился — false; появился, пропал или не изменился — null (просто растворение). */
internal fun priceRise(old: BigDecimal?, new: BigDecimal?): Boolean? {
    if (old == null || new == null) return null
    val c = new.compareTo(old)
    return if (c == 0) null else c > 0
}

/** Комиссия в заголовке блока: значение и знак (смена знака — растворение, изменение размера — прокрутка). */
internal data class FeeValue(val hundredths: Int, val mode: FeeMode)

internal fun feeRise(old: FeeValue, new: FeeValue): Boolean? =
    if (old.mode != new.mode || old.hundredths == new.hundredths) null else new.hundredths > old.hundredths

/**
 * Ключ смены результата: при другом направлении или знаке комиссии результат меняется целиком (сдвиг),
 * а при вводе суммы — на месте, без анимации.
 */
internal fun Conversion?.transitionKey(): Any? = this?.let { it.direction to it.feeMode }
