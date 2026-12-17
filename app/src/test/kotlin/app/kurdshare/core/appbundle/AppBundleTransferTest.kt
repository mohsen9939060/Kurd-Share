package app.kurdshare.core.appbundle

import app.kurdshare.core.transfer.ChannelPair
import app.kurdshare.core.transfer.MemorySink
import app.kurdshare.core.transfer.MemorySource
import app.kurdshare.core.transfer.Peer
import app.kurdshare.core.transfer.TransferState
import app.kurdshare.core.transfer.acceptInto
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two halves of the project together: an app bundle travels through the real encrypted transfer and is read back. */
class AppBundleTransferTest {
    @Test
    fun aBundleSurvivesTheTransferAndCanBeReadByTheReceiver() {
        val files = mapOf(
            "base.apk" to ByteArray(400_000) { (it * 7).toByte() },
            "split_config.arm64_v8a.apk" to ByteArray(90_000) { (it * 13).toByte() },
            "split_config.fa.apk" to ByteArray(2_000) { it.toByte() },
        )
        val manifest = BundleManifest(
            packageName = "com.example.demo", label = "برنامه‌ی آزمایشی", versionName = "2.0", versionCode = 20, senderSdk = 34,
            apks = files.map { ApkEntry(it.key, it.value.size.toLong()) },
        )
        val bundle = ByteArrayOutputStream().also { out ->
            AppBundle.write(out, manifest) { ByteArrayInputStream(files.getValue(it.name)) }
        }.toByteArray()

        ChannelPair().use { pair ->
            val sink = MemorySink()
            val receiver = Peer(pair.b, policy = acceptInto(sink))
            val sender = Peer(pair.a)
            assertTrue(sender.session.send(MemorySource("Demo_2.0.kurdapp", bundle)))
            val sent = sender.awaitState("sent") { it is TransferState.Completed || it is TransferState.Failed }
            val received = receiver.awaitState("received") { it is TransferState.Completed || it is TransferState.Failed }
            assertTrue("sender: $sent", sent is TransferState.Completed)
            assertTrue("receiver: $received", received is TransferState.Completed)

            val saved = sink.buffer.toByteArray()
            assertArrayEquals(bundle, saved)
            assertEquals(manifest, AppBundle.readManifest(ByteArrayInputStream(saved)))
            val apks = LinkedHashMap<String, ByteArray>()
            AppBundle.readApks(ByteArrayInputStream(saved)) { apk, input -> apks[apk.name] = input.readBytes() }
            for ((name, data) in files) assertArrayEquals(name, data, apks.getValue(name))
            sender.session.close()
            receiver.session.close()
        }
    }
}
