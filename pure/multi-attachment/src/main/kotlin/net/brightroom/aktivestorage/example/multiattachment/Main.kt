package net.brightroom.aktivestorage.example.multiattachment

import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import net.brightroom.aktivestorage.AktiveStorage
import net.brightroom.aktivestorage.ContentSource
import net.brightroom.aktivestorage.HmacReferenceSigner
import net.brightroom.aktivestorage.RecordRef
import net.brightroom.aktivestorage.metadata.exposed.ExposedMetadataStore
import net.brightroom.aktivestorage.storage.fs.FilesystemStorageService
import org.jetbrains.exposed.v1.jdbc.Database
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

fun main() = runBlocking {
    val secret = "demo-secret".encodeToByteArray()
    val metadata =
        ExposedMetadataStore(
            Database.connect("jdbc:h2:mem:multi;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver"),
        ).also { it.createSchema() }
    val service = FilesystemStorageService(Path("uploads"))
    val storage = AktiveStorage(service, metadata, HmacReferenceSigner(secret))

    val record = RecordRef("Post", "100")

    // has-one: avatar を 1 つ添付
    storage.attach(record, "avatar", ContentSource.ofBytes("a.png", "image/png", "avatar".encodeToByteArray()))
    println("avatar count=${storage.attachments(record, "avatar").size}")

    // has-many: documents に複数添付
    repeat(3) { i ->
        storage.attach(record, "documents", ContentSource.ofBytes("doc$i.txt", "text/plain", "doc$i".encodeToByteArray()))
    }
    val docs = storage.attachments(record, "documents")
    println("documents count=${docs.size}: ${docs.map { it.id.value }}")

    // 署名配信: 正常 / 期限切れ / 改ざん
    val blob = storage.blobOf(docs.first())!!

    val valid = storage.signedReference(blob, 5.minutes)
    println("valid token resolves: ${storage.resolveForDelivery(valid) != null}")

    // 過去時刻の Clock で署名すると、有効期限が過去になり expired として弾かれる
    val pastClock =
        object : Clock {
            override fun now(): Instant = Instant.fromEpochSeconds(0)
        }
    val expiredIssuer = AktiveStorage(service, metadata, HmacReferenceSigner(secret, pastClock), clock = pastClock)
    val expired = expiredIssuer.signedReference(blob, 5.minutes)
    println("expired token resolves: ${storage.resolveForDelivery(expired) != null}")

    // トークンの末尾 1 文字を書き換えると署名検証に失敗する
    val tampered = valid.dropLast(1) + if (valid.last() == 'A') 'B' else 'A'
    println("tampered token resolves: ${storage.resolveForDelivery(tampered) != null}")
}
