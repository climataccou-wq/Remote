package my.tvpult

import android.media.MediaCodec
import android.media.MediaFormat
import android.view.Surface
import dadb.Dadb
import java.io.ByteArrayOutputStream

// Живое видео: screenrecord на ТВ шлёт H.264, телефон декодирует
class Video(private val tv: Dadb, private val surface: Surface, private val say: (String) -> Unit) : Thread() {
    @Volatile private var running = true
    @Volatile private var stream: AutoCloseable? = null

    fun finish() {
        running = false
        Thread { try { stream?.close() } catch (_: Exception) {} }.start()
    }

    override fun run() {
        try {
            // screenrecord останавливается каждые 3 минуты, поэтому запускаем заново
            while (running) if (!session() && running) { say("ТВ не отдаёт видео"); break }
        } catch (e: Exception) {
            if (running) say("Видео остановлено: ${e.message}")
        } finally { surface.release() }
    }

    private fun session(): Boolean {
        val codec = MediaCodec.createDecoderByType("video/avc")
        var got = false
        val info = MediaCodec.BufferInfo()
        var time = 0L
        fun drain() {
            var i = codec.dequeueOutputBuffer(info, 10000)
            while (i != MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (i >= 0) { codec.releaseOutputBuffer(i, true); got = true }
                i = codec.dequeueOutputBuffer(info, 0)
            }
        }
        fun feed(nal: ByteArray) {
            var i = codec.dequeueInputBuffer(10000)
            while (i < 0 && running) { drain(); i = codec.dequeueInputBuffer(10000) }
            if (i < 0) return
            codec.getInputBuffer(i)!!.put(nal)
            val type = nal[4].toInt() and 0x1f
            val flags = if (type == 7 || type == 8) MediaCodec.BUFFER_FLAG_CODEC_CONFIG else 0
            time += 16000
            codec.queueInputBuffer(i, 0, nal.size, time, flags)
            drain()
        }
        try {
            codec.configure(MediaFormat.createVideoFormat("video/avc", 1280, 720), surface, null, 0)
            codec.start()
            tv.open("exec:screenrecord --output-format=h264 --size 1280x720 --bit-rate 4000000 -").use { s ->
                stream = s
                val chunk = ByteArray(16384)
                val cur = ByteArrayOutputStream()
                var zeros = 0
                while (running) {
                    val n = s.source.read(chunk)
                    if (n < 0) break
                    for (k in 0 until n) {
                        val b = chunk[k].toInt()
                        cur.write(b)
                        if (b == 1 && zeros >= 2) {
                            val end = cur.size() - if (zeros >= 3) 4 else 3
                            if (end > 4) feed(cur.toByteArray().copyOf(end))
                            cur.reset()
                            cur.write(byteArrayOf(0, 0, 0, 1))
                        }
                        zeros = if (b == 0) zeros + 1 else 0
                    }
                }
            }
        } finally { codec.release() }
        return got
    }
}
