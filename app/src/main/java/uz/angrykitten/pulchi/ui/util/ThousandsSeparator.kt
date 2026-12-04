package uz.angrykitten.pulchi.ui.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Groups the integer digits of a number by three with commas: "1250000.5" → "1,250,000.5". */
fun groupThousands(raw: String): String {
    if (raw.isEmpty()) return raw
    val sb = StringBuilder(raw.length + raw.length / 3)
    var i = 0
    while (i < raw.length) {
        val c = raw[i]
        if (!c.isDigit()) {
            sb.append(c)
            i++
            continue
        }
        val start = i
        while (i < raw.length && raw[i].isDigit()) i++
        val run = raw.substring(start, i)
        // Digits after a decimal point are a fraction: never grouped.
        if (start > 0 && raw[start - 1] == '.') {
            sb.append(run)
            continue
        }
        run.forEachIndexed { k, d ->
            if (k > 0 && (run.length - k) % 3 == 0) sb.append(',')
            sb.append(d)
        }
    }
    return sb.toString()
}

/**
 * Shows numeric input with comma thousands separators while the underlying value stays raw
 * ("1250000" is displayed as "1,250,000"). Works for calculator expressions too.
 */
object ThousandsSeparatorTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val out = groupThousands(raw)
        // Map: original index i → transformed index (count chars in out until i raw chars consumed).
        val origToTrans = IntArray(raw.length + 1)
        var o = 0
        var t = 0
        while (o < raw.length) {
            while (t < out.length && out[t] == ',' && raw[o] != ',') t++
            origToTrans[o] = t
            o++
            t++
        }
        origToTrans[raw.length] = out.length
        val transToOrig = IntArray(out.length + 1)
        var idx = 0
        for (ti in 0..out.length) {
            while (idx < raw.length && origToTrans[idx] < ti) idx++
            transToOrig[ti] = idx
        }
        return TransformedText(AnnotatedString(out), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = origToTrans[offset.coerceIn(0, raw.length)]
            override fun transformedToOriginal(offset: Int) = transToOrig[offset.coerceIn(0, out.length)]
        })
    }
}
