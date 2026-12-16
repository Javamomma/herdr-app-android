package herdr.core

import kotlin.test.Test
import kotlin.test.assertEquals

class PacedTest {
    @Test fun firstPostsThenTheSameIsSkipped() {
        val p = Paced<String>(1_000)
        assertEquals(Pace.Post, p.offer("a", 0))
        repeat(50) { assertEquals(Pace.Skip, p.offer("a", 10L + it)) }
        assertEquals(Pace.Skip, p.offer("a", 60_000))
    }

    @Test fun aChangeAfterTheGapPostsAtOnce() {
        val p = Paced<String>(1_000)
        p.offer("a", 0)
        assertEquals(Pace.Post, p.offer("b", 1_000))
    }

    @Test fun aChangeInsideTheGapWaitsOnceAndTheLatestIsPosted() {
        val p = Paced<String>(1_000)
        p.offer("a", 0)
        assertEquals(Pace.Wait(700), p.offer("b", 300))
        // A burst while the wait is due asks for nothing more.
        assertEquals(Pace.Skip, p.offer("c", 400))
        assertEquals(Pace.Skip, p.offer("d", 900))
        p.waited()
        assertEquals(Pace.Post, p.offer("d", 1_000))
        assertEquals(Pace.Skip, p.offer("d", 1_001))
    }

    @Test fun backToWhatIsShownInsideTheGapPostsNothing() {
        val p = Paced<String>(1_000)
        p.offer("a", 0)
        assertEquals(Pace.Wait(800), p.offer("b", 200))
        p.waited()
        assertEquals(Pace.Skip, p.offer("a", 1_000))
    }

    @Test fun atMostOnePostPerGapUnderAFlood() {
        val p = Paced<Int>(1_000)
        var posts = 0
        var waitUntil = -1L
        for (t in 0L until 10_000L step 20) {
            if (waitUntil in 0..t) { p.waited(); waitUntil = -1 }
            when (val step = p.offer((t / 20).toInt(), t)) {
                Pace.Post -> posts++
                is Pace.Wait -> waitUntil = t + step.ms
                Pace.Skip -> {}
            }
        }
        assertEquals(10, posts)
    }

    @Test fun forceAndForgetPostAgain() {
        val p = Paced<String>(1_000)
        p.offer("a", 0)
        assertEquals(Pace.Post, p.offer("a", 5, force = true))
        p.forget()
        assertEquals(Pace.Post, p.offer("a", 5_000))
    }
}
