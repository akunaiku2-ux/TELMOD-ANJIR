/**
 * @license
 * Copyright 2027 Sikik AAAA x CPPxCBBxADB
 * Apache-2.0
 */
package vaultline.model

/**
 * Pembanding nama natural biar file bernomor kayak episode2.mkv selalu nongol sebelum episode10.mkv (bukan urut alfabet mentah), lengkap sama tie-breaker nama asli dan id biar stabil lintas halaman.
 */

object NaturalNameComparator : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var ia = 0
        var ib = 0
        val la = a.length
        val lb = b.length
        while (ia < la && ib < lb) {
            val ca = a[ia]
            val cb = b[ib]
            if (ca.isDigit() && cb.isDigit()) {
                val startA = ia
                val startB = ib
                while (ia < la && a[ia].isDigit()) ia++
                while (ib < lb && b[ib].isDigit()) ib++
                val numCmp = compareDigitRuns(a, startA, ia, b, startB, ib)
                if (numCmp != 0) return numCmp
            } else {
                val foldCmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (foldCmp != 0) return foldCmp
                ia++
                ib++
            }
        }
        val lenCmp = (la - ia).compareTo(lb - ib)
        if (lenCmp != 0) return lenCmp
        return a.compareTo(b)
    }

    private fun compareDigitRuns(
        a: String,
        startA: Int,
        endA: Int,
        b: String,
        startB: Int,
        endB: Int,
    ): Int {
        var na = startA
        var nb = startB
        while (na < endA && a[na] == '0') na++
        while (nb < endB && b[nb] == '0') nb++
        val sigLenA = endA - na
        val sigLenB = endB - nb
        if (sigLenA != sigLenB) return sigLenA.compareTo(sigLenB)
        var k = 0
        while (k < sigLenA) {
            val diff = a[na + k].compareTo(b[nb + k])
            if (diff != 0) return diff
            k++
        }
        // Tie-break distinct zero-padded numbers deterministically (e.g., "file02" vs "file2").
        val rawLenCmp = (endA - startA).compareTo(endB - startB)
        if (rawLenCmp != 0) return rawLenCmp
        return 0
    }
}
