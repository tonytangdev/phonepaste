package io.github.tonytangdev.phonepaste

/** The computers this phone is paired with, in the order they were added, and the one it usually sends to. */
class PairedComputers(val all: List<PairedComputer> = emptyList(), chosen: Fingerprint? = null) {
    /** Null only when there is none at all. */
    val usual: PairedComputer? = with(chosen) ?: all.firstOrNull()

    val others: List<PairedComputer> = all.filter { it != usual }

    /** The usual one first, for the person to pick from. */
    val toPickFrom: List<PairedComputer> = listOfNotNull(usual) + others

    fun with(fingerprint: Fingerprint?): PairedComputer? = all.firstOrNull { it.fingerprint == fingerprint }

    /**
     * Who a share goes to without asking: the one [picked] already, or the only one. Null
     * with several: what is sent is often a password, and cannot be taken back.
     */
    fun withoutAsking(picked: Fingerprint?): PairedComputer? = with(picked) ?: all.singleOrNull()

    fun choosing(computer: PairedComputer) = PairedComputers(all, computer.fingerprint)

    /**
     * With [new], which is the usual one from now on: the person has just reached for it.
     * It takes the place of [insteadOf], whose pairing no longer worked, and of its own earlier self.
     */
    fun adding(new: PairedComputer, insteadOf: Fingerprint? = null): PairedComputers {
        val isReplaced = { old: PairedComputer -> old.fingerprint == new.fingerprint || old.fingerprint == insteadOf }
        val place = all.indexOfFirst(isReplaced).takeIf { it >= 0 } ?: all.size
        val kept = all.filterNot(isReplaced).toMutableList()
        kept.add(minOf(place, kept.size), new.copy(name = nameApart(new.name, kept.map { it.name })))
        return PairedComputers(kept, new.fingerprint)
    }

    fun removing(computer: PairedComputer) =
        PairedComputers(all.filter { it.fingerprint != computer.fingerprint }, usual?.fingerprint)

    /** Many computers are called the same out of the box, and the name is all there is to pick by. */
    private fun nameApart(name: String, taken: List<String>): String =
        (sequenceOf(name) + generateSequence(2) { it + 1 }.map { "$name ($it)" }).first { it !in taken }
}
