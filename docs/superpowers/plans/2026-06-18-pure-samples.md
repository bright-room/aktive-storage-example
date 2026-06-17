# pure/ サンプル群 実装計画

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** aktive-storage（Maven Central 0.0.2）のフレームワーク非依存な利用例を、`pure/` 配下の実行可能サンプル4種 + CI + Renovate として整備する。

**Architecture:** Gradle マルチモジュール。各サンプルは Kotlin JVM + `application` プラグインの `main()` アプリで `./gradlew :pure:<name>:run` で実行。aktive-storage は BOM 経由で公開版を参照。CI は依存壊れ検知のための単一 `build` ジョブ、Renovate は基本 automerge。

**Tech Stack:** Kotlin 2.4.0 / Gradle 9.5.1 (wrapper) / JDK 21 toolchain / aktive-storage 0.0.2 / Exposed (H2, PostgreSQL) / aws-sdk-kotlin S3 / Docker Compose (MinIO + Postgres)。

**注記:** これらは「動かして標準出力で挙動を確認する」デモアプリのため、検証は単体テストではなく「`run` の期待出力の目視」と「`./gradlew build` のコンパイル成功」で行う（TDD のテストファーストは適用しない）。

---

## ファイル構成

```
aktive-storage-example/
├── settings.gradle.kts                       # Task 1
├── build.gradle.kts                          # Task 1（ルート, plugin apply false）
├── gradle/libs.versions.toml                 # Task 1（バージョンカタログ）
├── gradle/wrapper/…  gradlew  gradlew.bat    # Task 1（本体からコピー: Gradle 9.5.1）
├── .gitignore                                # Task 1
├── README.md                                 # Task 8（上書き）
├── renovate.json                             # Task 7
├── .github/workflows/ci.yml                  # Task 6
└── pure/
    ├── quickstart/build.gradle.kts + src…    # Task 2
    ├── lifecycle/build.gradle.kts + src…     # Task 3
    ├── multi-attachment/build.gradle.kts + src… # Task 4
    └── s3-postgres/build.gradle.kts + src… + compose.yaml + README.md # Task 5
```

参照元（本体リポジトリ, コピー元）: `/Users/nonaka.koki/dev/ghq/github.com/bright-room/aktive-storage`

---

## Task 1: Gradle スキャフォールド

**Files:**
- Copy: `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle/libs.versions.toml`
- Create: `.gitignore`

- [ ] **Step 1: ラッパーを本体からコピー**

```bash
cd /Users/nonaka.koki/dev/ghq/github.com/bright-room/aktive-storage-example
SRC=/Users/nonaka.koki/dev/ghq/github.com/bright-room/aktive-storage
mkdir -p gradle/wrapper
cp "$SRC/gradlew" "$SRC/gradlew.bat" .
cp "$SRC/gradle/wrapper/gradle-wrapper.jar" "$SRC/gradle/wrapper/gradle-wrapper.properties" gradle/wrapper/
chmod +x gradlew
cat gradle/wrapper/gradle-wrapper.properties   # distributionUrl が gradle-9.5.1-bin.zip であること
```

- [ ] **Step 2: バージョンカタログを作成**

Create `gradle/libs.versions.toml`:

```toml
[versions]
kotlin = "2.4.0"
coroutines = "1.11.0"
kotlinx-io = "0.9.0"
aktive-storage = "0.0.2"
aws = "1.6.91"
h2 = "2.4.240"
postgresql = "42.7.11"

[libraries]
aktive-bom = { module = "net.bright-room.aktive-storage:bom", version.ref = "aktive-storage" }
aktive-core = { module = "net.bright-room.aktive-storage:core" }
aktive-fs = { module = "net.bright-room.aktive-storage:storage-fs" }
aktive-s3 = { module = "net.bright-room.aktive-storage:storage-s3" }
aktive-exposed = { module = "net.bright-room.aktive-storage:metadata-exposed-jdbc" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-io-core = { module = "org.jetbrains.kotlinx:kotlinx-io-core", version.ref = "kotlinx-io" }
aws-s3 = { module = "aws.sdk.kotlin:s3", version.ref = "aws" }
h2 = { module = "com.h2database:h2", version.ref = "h2" }
postgresql = { module = "org.postgresql:postgresql", version.ref = "postgresql" }

[plugins]
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
```

- [ ] **Step 3: settings.gradle.kts を作成**

Create `settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "aktive-storage-example"

include("pure:quickstart")
include("pure:lifecycle")
include("pure:multi-attachment")
include("pure:s3-postgres")
```

- [ ] **Step 4: ルート build.gradle.kts を作成**

Create `build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}
```

- [ ] **Step 5: .gitignore を作成**

Create `.gitignore`:

```gitignore
.gradle/
build/
**/build/
**/uploads/
uploads/
.kotlin/
.idea/
*.iml
```

- [ ] **Step 6: コミット**

```bash
git add gradlew gradlew.bat gradle/ settings.gradle.kts build.gradle.kts .gitignore
git commit -m "chore: scaffold Gradle multi-module build"
```

---

## Task 2: pure/quickstart（FS + H2）

**Files:**
- Create: `pure/quickstart/build.gradle.kts`
- Create: `pure/quickstart/src/main/kotlin/net/brightroom/aktivestorage/example/quickstart/Main.kt`

- [ ] **Step 1: build.gradle.kts を作成**

Create `pure/quickstart/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(platform(libs.aktive.bom))
    implementation(libs.aktive.core)
    implementation(libs.aktive.fs)
    implementation(libs.aktive.exposed)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.io.core)
    runtimeOnly(libs.h2)
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "net.brightroom.aktivestorage.example.quickstart.MainKt"
}
```

- [ ] **Step 2: Main.kt を作成**

Create `pure/quickstart/src/main/kotlin/net/brightroom/aktivestorage/example/quickstart/Main.kt`:

```kotlin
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
```

- [ ] **Step 3: 実行して期待出力を確認**

Run: `./gradlew :pure:quickstart:run -q`
Expected（順不同のログのあと）:
```
attached: id=... blobId=...
proxy 20 bytes, match=true
```

- [ ] **Step 4: コミット**

```bash
git add pure/quickstart
git commit -m "feat: add quickstart sample (filesystem + H2)"
```

---

## Task 3: pure/lifecycle（FS + H2）

**Files:**
- Create: `pure/lifecycle/build.gradle.kts`
- Create: `pure/lifecycle/src/main/kotlin/net/brightroom/aktivestorage/example/lifecycle/Main.kt`

- [ ] **Step 1: build.gradle.kts を作成**

Create `pure/lifecycle/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(platform(libs.aktive.bom))
    implementation(libs.aktive.core)
    implementation(libs.aktive.fs)
    implementation(libs.aktive.exposed)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.io.core)
    runtimeOnly(libs.h2)
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "net.brightroom.aktivestorage.example.lifecycle.MainKt"
}
```

- [ ] **Step 2: Main.kt を作成**

Create `pure/lifecycle/src/main/kotlin/net/brightroom/aktivestorage/example/lifecycle/Main.kt`:

> **0.0.2 制約:** 公開版 0.0.2 には `reclaimUnattached` / `purgeRecord` が無い。`detach(purgeBlob)`
> の削除セマンティクスと、`attachments` + `detach` による手動一括クリーンアップで表現する。

```kotlin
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
```

- [ ] **Step 3: 実行して期待出力を確認**

Run: `./gradlew :pure:lifecycle:run -q`
Expected:
```
[1] detach(purgeBlob=true): blobOf=null
[2] detach(purgeBlob=false): attachments(cover)=0, blobKept=true
[3] manual purge: avatar=0 documents=0
```

- [ ] **Step 4: コミット**

```bash
git add pure/lifecycle
git commit -m "feat: add lifecycle sample (detach purge semantics, 0.0.2)"
```

---

## Task 4: pure/multi-attachment（FS + H2）

**Files:**
- Create: `pure/multi-attachment/build.gradle.kts`
- Create: `pure/multi-attachment/src/main/kotlin/net/brightroom/aktivestorage/example/multiattachment/Main.kt`

- [ ] **Step 1: build.gradle.kts を作成**

Create `pure/multi-attachment/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(platform(libs.aktive.bom))
    implementation(libs.aktive.core)
    implementation(libs.aktive.fs)
    implementation(libs.aktive.exposed)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.io.core)
    runtimeOnly(libs.h2)
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "net.brightroom.aktivestorage.example.multiattachment.MainKt"
}
```

- [ ] **Step 2: Main.kt を作成**

Create `pure/multi-attachment/src/main/kotlin/net/brightroom/aktivestorage/example/multiattachment/Main.kt`:

```kotlin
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
```

- [ ] **Step 3: 実行して期待出力を確認**

Run: `./gradlew :pure:multi-attachment:run -q`
Expected:
```
avatar count=1
documents count=3: [..., ..., ...]
valid token resolves: true
expired token resolves: false
tampered token resolves: false
```

- [ ] **Step 4: コミット**

```bash
git add pure/multi-attachment
git commit -m "feat: add multi-attachment sample (has-many + signed delivery)"
```

---

## Task 5: pure/s3-postgres（MinIO + Postgres / docker compose）

**Files:**
- Create: `pure/s3-postgres/build.gradle.kts`
- Create: `pure/s3-postgres/src/main/kotlin/net/brightroom/aktivestorage/example/s3postgres/Main.kt`
- Create: `pure/s3-postgres/compose.yaml`
- Create: `pure/s3-postgres/README.md`

**注記:** MinIO はコンテナ起動直後まだ受付不可なことがあるため、healthcheck だけに頼らず `main()` 側に `listBuckets` のリトライ（最大 30s）を入れて堅牢化する。Postgres は `pg_isready` healthcheck を付ける。

- [ ] **Step 1: build.gradle.kts を作成**

Create `pure/s3-postgres/build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

dependencies {
    implementation(platform(libs.aktive.bom))
    implementation(libs.aktive.core)
    implementation(libs.aktive.s3)
    implementation(libs.aktive.exposed)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.aws.s3)
    runtimeOnly(libs.postgresql)
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass = "net.brightroom.aktivestorage.example.s3postgres.MainKt"
}
```

- [ ] **Step 2: Main.kt を作成**

Create `pure/s3-postgres/src/main/kotlin/net/brightroom/aktivestorage/example/s3postgres/Main.kt`:

```kotlin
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
```

- [ ] **Step 3: compose.yaml を作成**

Create `pure/s3-postgres/compose.yaml`:

```yaml
services:
  minio:
    image: minio/minio
    command: server /data --console-address ":9001"
    environment:
      MINIO_ROOT_USER: minioadmin
      MINIO_ROOT_PASSWORD: minioadmin
    ports:
      - "9000:9000"
      - "9001:9001"
  postgres:
    image: postgres:17
    environment:
      POSTGRES_USER: aktive
      POSTGRES_PASSWORD: aktive
      POSTGRES_DB: aktive
    ports:
      - "5432:5432"
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U aktive"]
      interval: 5s
      timeout: 3s
      retries: 10
```

- [ ] **Step 4: モジュール README を作成**

Create `pure/s3-postgres/README.md`:

````markdown
# s3-postgres サンプル

MinIO（S3 互換）+ PostgreSQL を使い、presigned redirect で配信する例。

## 実行

```bash
# このディレクトリで依存サービスを起動
docker compose -f pure/s3-postgres/compose.yaml up -d

# サンプルを実行
./gradlew :pure:s3-postgres:run

# 後片付け
docker compose -f pure/s3-postgres/compose.yaml down -v
```

期待出力（末尾）:

```
302 redirect -> http://localhost:9000/example/...
fetched 13 bytes, match=true
```

- MinIO コンソール: http://localhost:9001 （minioadmin / minioadmin）
````

- [ ] **Step 5: コンパイルを確認（docker 不要）**

Run: `./gradlew :pure:s3-postgres:compileKotlin -q`
Expected: BUILD SUCCESSFUL（コンパイルのみ。実行は docker 起動が必要）

- [ ] **Step 6: （任意・docker がある場合）実行して確認**

```bash
docker compose -f pure/s3-postgres/compose.yaml up -d
./gradlew :pure:s3-postgres:run -q
docker compose -f pure/s3-postgres/compose.yaml down -v
```
Expected 末尾: `fetched 13 bytes, match=true`

- [ ] **Step 7: コミット**

```bash
git add pure/s3-postgres
git commit -m "feat: add s3-postgres sample (MinIO + Postgres, presigned redirect)"
```

---

## Task 6: CI ワークフロー

**Files:**
- Create: `.github/workflows/ci.yml`

- [ ] **Step 1: ci.yml を作成**

Create `.github/workflows/ci.yml`:

```yaml
name: CI

on:
  pull_request:
  push:
    branches:
      - main

permissions:
  contents: read

concurrency:
  group: ${{ github.workflow }}-${{ github.ref }}
  cancel-in-progress: ${{ github.event_name == 'pull_request' }}

jobs:
  check:
    runs-on: ubuntu-latest
    timeout-minutes: 20
    steps:
      - uses: actions/checkout@df4cb1c069e1874edd31b4311f1884172cec0e10 # v6.0.3
        with:
          persist-credentials: false
      - name: Set up JDK
        uses: actions/setup-java@be666c2fcd27ec809703dec50e508c2fdc7f6654 # v5.2.0
        with:
          distribution: temurin
          java-version: "21"
      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@3f131e8634966bd73d06cc69884922b02e6faf92 # v6.2.0
      - name: Build all samples
        run: ./gradlew build
```

- [ ] **Step 2: ローカルで build が通ることを確認**

Run: `./gradlew build -q`
Expected: BUILD SUCCESSFUL（全 `pure:*` モジュールがコンパイル & アセンブルされる）

- [ ] **Step 3: コミット**

```bash
git add .github/workflows/ci.yml
git commit -m "ci: add build check workflow"
```

---

## Task 7: Renovate

**Files:**
- Create: `renovate.json`

- [ ] **Step 1: renovate.json を作成**

Create `renovate.json`:

```json
{
  "$schema": "https://docs.renovatebot.com/renovate-schema.json",
  "extends": ["config:recommended"],
  "timezone": "Asia/Tokyo",
  "schedule": ["before 9am on saturday"],
  "labels": ["Kind: Dependencies"],
  "prConcurrentLimit": 0,
  "prHourlyLimit": 0,
  "separateMinorPatch": true,
  "minimumReleaseAge": "7 days",
  "automerge": true,
  "major": { "minimumReleaseAge": "14 days", "automerge": false }
}
```

- [ ] **Step 2: JSON が妥当か確認**

Run: `python3 -c "import json; json.load(open('renovate.json')); print('ok')"`
Expected: `ok`

- [ ] **Step 3: コミット**

```bash
git add renovate.json
git commit -m "ci: add Renovate config (automerge minor/patch)"
```

---

## Task 8: トップ README

**Files:**
- Modify: `README.md`

- [ ] **Step 1: README.md を作成（上書き）**

Create `README.md`:

````markdown
# aktive-storage-example

[aktive-storage](https://github.com/bright-room/aktive-storage) の利用サンプル集。

現状はフレームワーク非依存の `pure/` サンプルのみ。各サンプルは `main()` を持つ実行可能アプリで、
`./gradlew :pure:<name>:run` で動かして標準出力で挙動を確認できる。

## 必要環境

- JDK 21+
- `s3-postgres` サンプルのみ Docker / Docker Compose

## サンプル一覧

| モジュール | バックエンド | 内容 |
|---|---|---|
| `pure:quickstart` | FS + H2(mem) | 添付して `Delivery.Proxy` でストリーム配信する最小例 |
| `pure:lifecycle` | FS + H2(mem) | `detach` / `reclaimUnattached` / `purgeRecord` の削除・GC |
| `pure:multi-attachment` | FS + H2(mem) | has-one / has-many と署名配信（正常・期限切れ・改ざん）|
| `pure:s3-postgres` | MinIO + Postgres | presigned redirect 配信（[手順](pure/s3-postgres/README.md)）|

## 実行

```bash
# 外部依存なしで動くサンプル
./gradlew :pure:quickstart:run
./gradlew :pure:lifecycle:run
./gradlew :pure:multi-attachment:run

# S3 サンプル（要 Docker）
docker compose -f pure/s3-postgres/compose.yaml up -d
./gradlew :pure:s3-postgres:run
docker compose -f pure/s3-postgres/compose.yaml down -v
```

aktive-storage は Maven Central の公開版（BOM `0.0.2`）を参照している。
````

- [ ] **Step 2: コミット**

```bash
git add README.md
git commit -m "docs: document samples in top-level README"
```

---

## 最終検証

- [ ] **全体ビルド**

Run: `./gradlew build -q`
Expected: BUILD SUCCESSFUL

- [ ] **外部依存なしサンプルの実行**

Run:
```bash
./gradlew :pure:quickstart:run -q
./gradlew :pure:lifecycle:run -q
./gradlew :pure:multi-attachment:run -q
```
Expected: 各 Task の期待出力どおり（`match=true` / `null` / `false` 等）

- [ ] **（docker がある場合）S3 サンプル**

Run:
```bash
docker compose -f pure/s3-postgres/compose.yaml up -d
./gradlew :pure:s3-postgres:run -q
docker compose -f pure/s3-postgres/compose.yaml down -v
```
Expected 末尾: `fetched 13 bytes, match=true`
