package io.github.tonytangdev.phonepaste

import org.junit.Assert.assertEquals
import org.junit.Test

/** Which computers the phone knows and which one it sends to, as its person sees them. */
class SeveralComputersTest {
    private fun computer(id: String, name: String) = PairedComputer(Fingerprint(id), name, id)

    private val macbook = computer("a1", "macbook-pro")
    private val mini = computer("b2", "mac-mini")
    private val studio = computer("c3", "mac-studio")
    private val all = PairedComputers(listOf(macbook, mini, studio), macbook.fingerprint)

    private fun PairedComputers.names() = all.map { it.name }

    @Test
    fun `a computer added to others is sent to and the others stay paired`() {
        val computers = PairedComputers(listOf(macbook)).adding(mini)

        assertEquals(mini, computers.usual)
        assertEquals(listOf(macbook), computers.others)
    }

    @Test
    fun `the share sheet starts with the usual computer`() {
        assertEquals(listOf(studio, macbook, mini), all.choosing(studio).toPickFrom)
    }

    @Test
    fun `a share goes straight to the only computer or the one picked and otherwise asks`() {
        assertEquals(macbook, PairedComputers(listOf(macbook)).withoutAsking(picked = null))
        assertEquals(mini, all.withoutAsking(picked = mini.fingerprint))
        assertEquals(null, all.withoutAsking(picked = null))
        assertEquals(null, all.withoutAsking(picked = Fingerprint("d4")))
    }

    @Test
    fun `a second computer of the same name can be told apart`() {
        val computers = PairedComputers().adding(macbook).adding(computer("d4", "macbook-pro"))
            .adding(computer("e5", "macbook-pro"))

        assertEquals(listOf("macbook-pro", "macbook-pro (2)", "macbook-pro (3)"), computers.names())
    }

    @Test
    fun `a computer paired once more is there once and keeps its name`() {
        val computers = all.adding(mini)

        assertEquals(listOf("macbook-pro", "mac-mini", "mac-studio"), computers.names())
    }

    @Test
    fun `pairing again replaces the pairing that no longer works`() {
        val reinstalled = computer("d4", "mac-mini")

        val computers = all.adding(reinstalled, insteadOf = mini.fingerprint)

        assertEquals(listOf(macbook, reinstalled, studio), computers.all)
    }

    @Test
    fun `removing another computer keeps sending to the usual one`() {
        val computers = all.choosing(studio).removing(macbook)

        assertEquals(studio, computers.usual)
        assertEquals(listOf(mini, studio), computers.all)
    }

    @Test
    fun `removing the usual computer goes on with one that is left`() {
        assertEquals(mini, all.removing(macbook).usual)
        assertEquals(null, PairedComputers(listOf(macbook)).removing(macbook).usual)
    }
}
