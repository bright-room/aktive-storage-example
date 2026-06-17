package net.brightroom.aktivestorage.example.quickstart

import kotlinx.coroutines.runBlocking
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.readByteArray
import net.brightroom.aktivestorage.AktiveStorage
import net.brightroom.aktivestorage.ContentSource
import net.brightroom.aktivestorage.Delivery
import net.brightroom.aktivestorage.HmacReferenceSigner
import net.brightroom.aktivestorage.RecordRef
import net.brightroom.aktivestorage.metadata.exposed.ExposedMetadataStore
import net.brightroom.aktivestorage.storage.fs.FilesystemStorageService
import org.jetbrains.exposed.v1.jdbc.Database
import kotlin.time.Duration.Companion.minutes

fun main() = runBlocking {
    // メタデータは H2 のインメモリ DB、実体はローカル FS（uploads/）に置く
    val metadata =
        ExposedMetadataStore(
            Database.connect("jdbc:h2:mem:quickstart;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver"),
        ).also { it.createSchema() }

    val storage =
        AktiveStorage(
            service = FilesystemStorageService(Path("uploads")),
            metadata = metadata,
            signer = HmacReferenceSigner("change-me-in-production".encodeToByteArray()),
        )

    // User#42 の avatar スロットにバイト列を添付
    val payload = "hello-aktive-storage".encodeToByteArray()
    val attachment =
        storage.attach(
            RecordRef("User", "42"),
            "avatar",
            ContentSource.ofBytes("avatar.png", "image/png", payload),
        )
    println("attached: id=${attachment.id.value} blobId=${attachment.blobId.value}")

    // 署名付き・期限付きトークンを発行し、配信方法を解決する
    val blob = storage.blobOf(attachment)!!
    val token = storage.signedReference(blob, 5.minutes)
    when (val delivery = storage.resolveForDelivery(token)) {
        is Delivery.Redirect -> println("302 redirect -> ${delivery.url.value}")
        is Delivery.Proxy -> {
            val bytes = delivery.stream.buffered().readByteArray()
            println("proxy ${delivery.blob.byteSize} bytes, match=${bytes.contentEquals(payload)}")
        }
        null -> println("invalid or expired token")
    }
}
