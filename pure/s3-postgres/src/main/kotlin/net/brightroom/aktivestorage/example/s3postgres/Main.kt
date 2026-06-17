package net.brightroom.aktivestorage.example.s3postgres

import aws.sdk.kotlin.runtime.auth.credentials.StaticCredentialsProvider
import aws.sdk.kotlin.services.s3.S3Client
import aws.sdk.kotlin.services.s3.createBucket
import aws.sdk.kotlin.services.s3.listBuckets
import aws.smithy.kotlin.runtime.auth.awscredentials.Credentials
import aws.smithy.kotlin.runtime.net.url.Url
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import net.brightroom.aktivestorage.AktiveStorage
import net.brightroom.aktivestorage.ContentSource
import net.brightroom.aktivestorage.Delivery
import net.brightroom.aktivestorage.HmacReferenceSigner
import net.brightroom.aktivestorage.RecordRef
import net.brightroom.aktivestorage.metadata.exposed.ExposedMetadataStore
import net.brightroom.aktivestorage.storage.s3.S3StorageService
import org.jetbrains.exposed.v1.jdbc.Database
import java.net.HttpURLConnection
import java.net.URI
import kotlin.time.Duration.Companion.minutes

private const val BUCKET = "example"

fun main() =
    runBlocking {
        val client =
            S3Client {
                region = "us-east-1"
                endpointUrl = Url.parse("http://localhost:9000")
                forcePathStyle = true
                credentialsProvider = StaticCredentialsProvider(Credentials("minioadmin", "minioadmin"))
            }

        // MinIO が受付可能になるまで待つ
        awaitS3(client)

        // バケットを用意（既存なら無視）
        try {
            client.createBucket { bucket = BUCKET }
            println("bucket created: $BUCKET")
        } catch (e: Exception) {
            println("bucket already exists: ${e.message}")
        }

        val metadata =
            ExposedMetadataStore(
                Database.connect(
                    "jdbc:postgresql://localhost:5432/aktive",
                    driver = "org.postgresql.Driver",
                    user = "aktive",
                    password = "aktive",
                ),
            ).also { it.createSchema() }

        val storage =
            AktiveStorage(
                service = S3StorageService(client, BUCKET),
                metadata = metadata,
                signer = HmacReferenceSigner("change-me-in-production".encodeToByteArray()),
            )

        // 添付して presigned redirect で配信
        val payload = "hello-from-s3".encodeToByteArray()
        val attachment =
            storage.attach(
                RecordRef("User", "42"),
                "avatar",
                ContentSource.ofBytes("avatar.png", "image/png", payload),
            )
        val blob = storage.blobOf(attachment)!!
        val token = storage.signedReference(blob, 5.minutes)

        when (val delivery = storage.resolveForDelivery(token)) {
            is Delivery.Redirect -> {
                println("302 redirect -> ${delivery.url.value}")
                val conn = URI.create(delivery.url.value).toURL().openConnection() as HttpURLConnection
                conn.connectTimeout = 5_000
                conn.readTimeout = 5_000
                val fetched = conn.inputStream.use { it.readBytes() }
                println("fetched ${fetched.size} bytes, match=${fetched.contentEquals(payload)}")
            }
            is Delivery.Proxy -> println("proxy ${delivery.blob.byteSize} bytes")
            null -> println("invalid or expired token")
        }

        client.close()
    }

private suspend fun awaitS3(
    client: S3Client,
    attempts: Int = 30,
) {
    repeat(attempts) { i ->
        try {
            client.listBuckets {}
            return
        } catch (e: Exception) {
            if (i == attempts - 1) throw e
            println("waiting for S3... (${i + 1}/$attempts)")
            delay(1_000)
        }
    }
}
