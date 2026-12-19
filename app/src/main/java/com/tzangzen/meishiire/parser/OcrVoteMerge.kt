package com.tzangzen.meishiire.parser

import com.tzangzen.meishiire.OcrResult

object OcrVoteMerge {
    const val ORIG_WEIGHT = 3.0
    const val MIN_VOTES = 2.0
    const val CHAR_MARGIN = 5.0
    const val LEN_MARGIN = 6.0

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val STRIP_REGEX = Regex("[._\\-・\\s]+")

    private data class FieldVoteOutcome(
        val value: String,
        val sourceIndex: Int?
    )

    fun vote(results: List<OcrResult>): OcrResult {
        if (results.isEmpty()) return OcrResult()
        if (results.size <= 1) return results[0]

        val r0 = results[0]
        val company = voteField(results.map { it.company }).value
        val department = voteField(results.map { it.department }).value
        val title = voteField(results.map { it.title }).value
        val address = voteField(results.map { it.address }).value
        val email = voteField(results.map { it.email }).value
        val website = voteField(results.map { it.website }).value

        val nameOutcome = voteField(results.map { it.lastName + it.firstName })
        val (lastName, firstName) = if (nameOutcome.sourceIndex != null) {
            val src = results[nameOutcome.sourceIndex]
            src.lastName to src.firstName
        } else {
            val splitAt = r0.lastName.length.coerceIn(0, nameOutcome.value.length)
            nameOutcome.value.substring(0, splitAt) to nameOutcome.value.substring(splitAt)
        }

        return r0.copy(
            lastName = lastName,
            firstName = firstName,
            company = company,
            department = department,
            title = title,
            email = email,
            website = website,
            address = address
        )
    }

    private fun norm(s: String): String = s.replace(WHITESPACE_REGEX, "").lowercase()

    private fun strip(s: String): String = s.replace(STRIP_REGEX, "")

    private fun voteField(vals: List<String>): FieldVoteOutcome {
        val n0 = vals[0]
        val nn = norm(n0)

        val g = LinkedHashMap<String, Double>()
        val rep = HashMap<String, Int>()
        for (i in vals.indices) {
            val x = norm(vals[i])
            if (x.isEmpty()) continue
            val w = if (i == 0) ORIG_WEIGHT else 1.0
            g[x] = (g[x] ?: 0.0) + w
            if (!rep.containsKey(x)) {
                rep[x] = i
            }
        }

        if (g.isEmpty()) return FieldVoteOutcome(n0, 0)

        var bn = ""
        var bestVote = -1.0
        for ((x, v) in g) {
            if (bn.isEmpty() || v > bestVote || (v == bestVote && x == nn && bn != nn)) {
                bn = x
                bestVote = v
            }
        }

        if (n0.isEmpty()) {
            return if (bestVote >= MIN_VOTES) {
                val idx = rep.getValue(bn)
                FieldVoteOutcome(vals[idx], idx)
            } else {
                FieldVoteOutcome(n0, 0)
            }
        }

        val sb = StringBuilder(n0.length)
        for (j in n0.indices) {
            val charVotes = LinkedHashMap<Char, Double>()
            for (i in vals.indices) {
                if (vals[i].length != n0.length) continue
                val ch = vals[i][j]
                val w = if (i == 0) ORIG_WEIGHT else 1.0
                charVotes[ch] = (charVotes[ch] ?: 0.0) + w
            }
            val origChar = n0[j]
            var bestChar = origChar
            var bestCharVote = -1.0
            for ((ch, v) in charVotes) {
                if (bestCharVote < 0.0 || v > bestCharVote || (v == bestCharVote && ch == origChar && bestChar != origChar)) {
                    bestChar = ch
                    bestCharVote = v
                }
            }
            val origCharVote = charVotes[origChar] ?: 0.0
            val chosen = if (bestChar != origChar && bestCharVote - origCharVote >= CHAR_MARGIN) {
                bestChar
            } else {
                origChar
            }
            sb.append(chosen)
        }
        val charPick = sb.toString()

        if (bn != nn &&
            bestVote >= MIN_VOTES &&
            bn.length != nn.length &&
            !nn.contains(bn) &&
            !bn.contains(nn) &&
            strip(bn) != strip(nn) &&
            bestVote - (g[nn] ?: 0.0) >= LEN_MARGIN
        ) {
            val idx = rep.getValue(bn)
            return FieldVoteOutcome(vals[idx], idx)
        }

        return FieldVoteOutcome(charPick, null)
    }
}
