package com.oneloneraven.deaftly.core.correction

import java.io.InputStream
import kotlin.math.exp

// One exported node row: feature, threshold, left, right, leaf, value.
private class Node(
    columns: List<String>,
) {
    private val c = columns.iterator()
    val feature = c.next().toInt()
    val threshold = c.next().toDouble()
    val left = c.next().toInt()
    val right = c.next().toInt()
    val leaf = c.next() == "1"
    val value = c.next().toDouble()
}

private class Tree(
    val feature: IntArray,
    val threshold: DoubleArray,
    val left: IntArray,
    val right: IntArray,
    val leaf: BooleanArray,
    val value: DoubleArray,
) {
    fun value(x: DoubleArray): Double {
        var node = 0
        while (!leaf[node]) node = if (x[feature[node]] <= threshold[node]) left[node] else right[node]
        return value[node]
    }
}

// scikit-learn's HistGradientBoostingClassifier for two classes, from the flat node arrays it was exported as.
internal class TreeModel private constructor(
    private val baseline: Double,
    val threshold: Double,
    val features: List<String>,
    private val trees: List<Tree>,
) {
    fun probability(x: DoubleArray): Double {
        var raw = baseline
        for (tree in trees) raw += tree.value(x)
        return 1.0 / (1.0 + exp(-raw))
    }

    companion object {
        fun read(input: InputStream): TreeModel {
            val lines = input.bufferedReader().readLines().iterator()

            fun field(name: String): String {
                val (key, value) = lines.next().split('\t')
                check(key == name) { "Expected $name, found $key" }
                return value
            }
            val baseline = field("baseline").toDouble()
            val threshold = field("threshold").toDouble()
            val features = field("features").split(',')
            val trees = ArrayList<Tree>()
            while (lines.hasNext()) {
                val rows = List(field("tree").toInt()) { Node(lines.next().split('\t')) }
                trees +=
                    Tree(
                        IntArray(rows.size) { rows[it].feature },
                        DoubleArray(rows.size) { rows[it].threshold },
                        IntArray(rows.size) { rows[it].left },
                        IntArray(rows.size) { rows[it].right },
                        BooleanArray(rows.size) { rows[it].leaf },
                        DoubleArray(rows.size) { rows[it].value },
                    )
            }
            return TreeModel(baseline, threshold, features, trees)
        }
    }
}
