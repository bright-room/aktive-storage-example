package net.brightroom.aktivestorage.example.lifecycle

import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import net.brightroom.aktivestorage.AktiveStorage
import net.brightroom.aktivestorage.ContentSource
import net.brightroom.aktivestorage.HmacReferenceSigner
import net.brightroom.aktivestorage.RecordRef
import net.brightroom.aktivestorage.metadata.exposed.ExposedMetadataStore
import net.brightroom.aktivestorage.storage.fs.FilesystemStorageService
import org.jetbrains.exposed.v1.jdbc.Database

fun main() = runBlocking {
    val metadata =
        ExposedMetadataStore(
            Database.connect("jdbc:h2:mem:lifecycle;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver"),
        ).also { it.createSchema() }
    val storage =
        AktiveStorage(
            service = FilesystemStorageService(Path("uploads")),
            metadata = metadata,
            signer = HmacReferenceSigner("demo".encodeToByteArray()),
        )

    val record = RecordRef("User", "1")

    // 1) detach(purgeBlob=true): 添付も実体(Blob)も削除 -> blobOf は null
    val a1 = storage.attach(record, "avatar", ContentSource.ofBytes("a.png", "image/png", "one".encodeToByteArray()))
    storage.detach(a1, purgeBlob = true)
    println("[1] detach(purgeBlob=true): blobOf=${storage.blobOf(a1)}")

    // 2) detach(purgeBlob=false): 添付は外れるが Blob は残る(孤立) -> blobOf はまだ取得できる
    val a2 = storage.attach(record, "cover", ContentSource.ofBytes("c.png", "image/png", "two".encodeToByteArray()))
    storage.detach(a2, purgeBlob = false)
    println(
        "[2] detach(purgeBlob=false): attachments(cover)=${storage.attachments(record, "cover").size}, " +
            "blobKept=${storage.blobOf(a2) != null}",
    )

    // 3) レコードの全添付を手動で一括クリーンアップ（attachments を回して detach）
    storage.attach(record, "avatar", ContentSource.ofBytes("a.png", "image/png", "x".encodeToByteArray()))
    storage.attach(record, "documents", ContentSource.ofBytes("d1.txt", "text/plain", "y".encodeToByteArray()))
    storage.attach(record, "documents", ContentSource.ofBytes("d2.txt", "text/plain", "z".encodeToByteArray()))
    for (name in listOf("avatar", "documents")) {
        for (att in storage.attachments(record, name)) {
            storage.detach(att, purgeBlob = true)
        }
    }
    println(
        "[3] manual purge: avatar=${storage.attachments(record, "avatar").size} " +
            "documents=${storage.attachments(record, "documents").size}",
    )
}
