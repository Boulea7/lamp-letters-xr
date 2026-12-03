package io.github.boulea7.lampletters.core.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Regression for the fixed `<name>.tmp` collision: many threads writing the
 * same [AtomicJsonFile] concurrently used to truncate/rename one shared tmp
 * and lose most writes. Unique temp names must make every write succeed and
 * leave no temp files behind.
 */
class AtomicJsonFileConcurrencyTest {

    @Rule
    @JvmField
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun concurrentWritesToSameFileAllSucceedAndLeaveNoTmp() {
        val dir = tempFolder.newFolder("atomic-concurrent")
        val target = File(dir, "user_letters.json")
        val atomic = AtomicJsonFile(target)

        val threads = 8
        val writesPerThread = 100
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val failures = AtomicInteger(0)
        val written = java.util.Collections.synchronizedSet(HashSet<String>())

        repeat(threads) { t ->
            pool.submit {
                try {
                    start.await()
                    repeat(writesPerThread) { i ->
                        val payload = """{"thread":$t,"i":$i}"""
                        written.add(payload)
                        try {
                            atomic.write(payload)
                        } catch (_: Throwable) {
                            failures.incrementAndGet()
                        }
                    }
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                } finally {
                    done.countDown()
                }
            }
        }
        start.countDown()
        assertTrue("workers did not finish in time", done.await(60, TimeUnit.SECONDS))
        pool.shutdown()
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))

        assertEquals("concurrent writes must not fail", 0, failures.get())
        assertTrue(target.exists())
        assertTrue("final content must be one of the written snapshots", target.readText() in written)

        val leftovers = dir.listFiles { f -> f.name.startsWith("user_letters.json") && f.name.endsWith(".tmp") }
        assertTrue("unique temp files must be renamed/cleaned", leftovers == null || leftovers.isEmpty())
    }
}
