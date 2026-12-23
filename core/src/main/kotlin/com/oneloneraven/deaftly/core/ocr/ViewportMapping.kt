package com.oneloneraven.deaftly.core.ocr

public class ViewportMapping(
    private val visible: BoundingBox,
) {
    init {
        require(visible.width > 0f && visible.height > 0f) { "Visible area must not be empty" }
    }

    public fun toViewport(point: Point): Point = Point((point.x - visible.left) / visible.width, (point.y - visible.top) / visible.height)

    public fun toViewport(quad: Quad): Quad = Quad(quad.points.map(::toViewport))

    public companion object {
        public fun of(
            frame: RecognitionFrame,
            crop: BoundingBox?,
        ): ViewportMapping =
            ViewportMapping(
                crop?.let { frame.toUpright(it) } ?: BoundingBox(0f, 0f, frame.uprightWidth.toFloat(), frame.uprightHeight.toFloat()),
            )
    }
}
