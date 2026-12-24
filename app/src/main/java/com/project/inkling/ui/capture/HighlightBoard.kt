package com.project.inkling.ui.capture

/** 글의 [start]부터 [end] 앞까지. */
data class TextSpan(val start: Int, val end: Int) {
    fun overlaps(other: TextSpan): Boolean = start < other.end && other.start < end

    operator fun contains(offset: Int): Boolean = offset >= start && offset < end
}

/** 칠한 곳 하나. [id]는 칠이 바뀌어도 같은 칠인지 알아보는 값이다. */
data class Highlight(val id: Int, val span: TextSpan)

/** 선택 손잡이가 바꾸는 쪽. */
enum class HandleEdge { START, END }

/** 손잡이를 [offset]까지 끌었을 때의 범위. 반대쪽 끝을 넘지 않고 한 글자는 남긴다. */
internal fun TextSpan.movedEdge(edge: HandleEdge, offset: Int): TextSpan = when (edge) {
    HandleEdge.START -> TextSpan(offset.coerceIn(0, end - 1), end)
    HandleEdge.END -> TextSpan(start, offset.coerceAtLeast(start + 1))
}

/**
 * 칠한 곳들. 담은 순서대로 두고, 서로 겹치지 않는다.
 *
 * 바뀐 것이 없으면 자기 자신을 돌려줘 되돌리기 이력에 쌓이지 않게 한다.
 *
 * @param latestId 가장 최근에 고른 칠. 진한 색과 손잡이로 보인다.
 */
data class HighlightBoard(
    val highlights: List<Highlight> = emptyList(),
    val latestId: Int? = null,
) {
    fun paint(span: TextSpan): HighlightBoard {
        val overlapping = highlights.filter { highlight -> highlight.span.overlaps(span) }
        if (overlapping.isEmpty()) {
            val id = nextId()
            return HighlightBoard(highlights + Highlight(id, span), latestId = id)
        }
        val merged = Highlight(overlapping.first().id, union(span, overlapping))
        if (overlapping.size == 1 && merged == overlapping.first()) return select(merged.id)
        return merge(merged, overlapping)
    }

    /** 칠 하나의 범위를 [span]으로 바꾼다. 다른 칠과 겹치면 하나로 합친다. */
    fun resize(id: Int, span: TextSpan): HighlightBoard {
        val target = highlights.firstOrNull { it.id == id } ?: return this
        if (target.span == span) return select(id)
        val others = highlights.filter { it.id != id && it.span.overlaps(span) }
        val involved = highlights.filter { it == target || it in others }
        return merge(Highlight(involved.first().id, union(span, others)), involved)
    }

    /** [span]과 겹치는 부분만 지운다. 가운데를 지우면 둘로 나뉜다. */
    fun erase(span: TextSpan, text: String): HighlightBoard {
        if (highlights.none { highlight -> highlight.span.overlaps(span) }) return this
        var newId = nextId()
        val remaining = highlights.flatMap { highlight ->
            if (!highlight.span.overlaps(span)) return@flatMap listOf(highlight)
            val pieces = listOfNotNull(
                trimmedSpan(text, highlight.span.start, minOf(highlight.span.end, span.start)),
                trimmedSpan(text, maxOf(highlight.span.start, span.end), highlight.span.end),
            )
            pieces.mapIndexed { index, piece ->
                Highlight(if (index == 0) highlight.id else newId++, piece)
            }
        }
        return HighlightBoard(remaining, latestId = keptLatestId(remaining))
    }

    fun remove(id: Int): HighlightBoard {
        if (highlights.none { it.id == id }) return this
        val remaining = highlights.filterNot { it.id == id }
        return HighlightBoard(remaining, latestId = keptLatestId(remaining))
    }

    fun select(id: Int): HighlightBoard =
        if (id == latestId || highlights.none { it.id == id }) this else copy(latestId = id)

    /** 글을 벗어나는 칠을 뺀 것. 저장해 둔 칠보다 짧은 글이 오거나 글이 아직 없을 수 있다. */
    fun within(text: String?): HighlightBoard {
        val length = text?.length ?: 0
        val remaining = highlights.filter { it.span.end <= length }
        if (remaining.size == highlights.size) return this
        return HighlightBoard(remaining, latestId = keptLatestId(remaining))
    }

    fun at(offset: Int): Highlight? = highlights.firstOrNull { offset in it.span }

    /** [replaced]를 빼고, 그 가운데 [merged]와 id가 같은 자리에 [merged]를 둔다. */
    private fun merge(merged: Highlight, replaced: List<Highlight>): HighlightBoard {
        val remaining = highlights.mapNotNull { highlight ->
            when {
                highlight.id == merged.id -> merged
                highlight in replaced -> null
                else -> highlight
            }
        }
        return HighlightBoard(remaining, latestId = merged.id)
    }

    private fun union(span: TextSpan, others: List<Highlight>): TextSpan = TextSpan(
        start = others.fold(span.start) { start, other -> minOf(start, other.span.start) },
        end = others.fold(span.end) { end, other -> maxOf(end, other.span.end) },
    )

    private fun nextId(): Int = (highlights.maxOfOrNull { it.id } ?: 0) + 1

    private fun keptLatestId(remaining: List<Highlight>): Int? =
        latestId.takeIf { id -> remaining.any { it.id == id } } ?: remaining.lastOrNull()?.id
}
