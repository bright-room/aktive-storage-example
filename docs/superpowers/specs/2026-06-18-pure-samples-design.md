# aktive-storage-example: `pure/` サンプル群 設計

- 日付: 2026-06-18
- 対象: [aktive-storage](https://github.com/bright-room/aktive-storage) のフレームワーク非依存な利用サンプル
- リポジトリ: `aktive-storage-example`

## 背景・目的

`aktive-storage` は Rails ActiveStorage 風の、JVM/Kotlin 製ファイル添付ツールキット。Web
フレームワークにも ORM にもロックインしないポート&アダプタ構成で、現状はフレームワーク非依存の
実装のみが公開されている。

このリポジトリでは、まず**フレームワーク非依存**の利用例を `pure/` ディレクトリ配下にサブモジュール
として並べる。将来 Spring / Ktor などフレームワーク依存の例を別ディレクトリに追加できるよう、
`pure/` という名前空間を切っておく。

サンプルはすべて **`main()` を持つ実行可能アプリ**（`application` プラグイン）とし、
`./gradlew :pure:<name>:run` で動かして標準出力で各ステップを追える形にする。

## 対象ライブラリ API（要点）

`AktiveStorage` の主操作（**公開版 0.0.2 で利用可能なもの**）:

- `attach(RecordRef, name, ContentSource)` → `Attachment`: レコード（例 `User#42`）の名前付き
  スロット（`avatar` 等）にバイト列を添付
- `attachments(record, name)` / `blobOf(attachment)`: 取得
- `detach(attachment, purgeBlob)`: 添付解除（`purgeBlob=true` で実体も削除、`false` で Blob を残す）
- `signedReference(blob, duration)` → 署名付き期限トークン
- `resolveForDelivery(token)` → `Delivery.Redirect`(S3=presigned) / `Delivery.Proxy`(FS=stream) / `null`

コンストラクタ（0.0.2）: `AktiveStorage(StorageService, MetadataStore, ReferenceSigner, KeyGenerator, Clock)`
（`KeyGenerator` / `Clock` は既定値あり）。

差し替え可能なポート: `StorageService`(FS/S3)、`MetadataStore`(Exposed JDBC)、
`ReferenceSigner`(HMAC)、`KeyGenerator`。

> **注意（バージョン差）:** `purgeRecord` / `reclaimUnattached`（孤立 Blob の GC）や `Checksum`
> ポートは未リリースの開発版で追加されたもので、**公開版 0.0.2 には存在しない**。本サンプルは
> 0.0.2 の範囲に限定する（lifecycle サンプルを参照）。

## 全体構成

```
aktive-storage-example/
├── settings.gradle.kts          # include("pure:quickstart") 等
├── build.gradle.kts             # ルート（最小限）
├── gradle/
│   ├── libs.versions.toml        # バージョンカタログ（本体と整合）
│   └── wrapper/                  # Gradle Wrapper 8.x
├── gradlew / gradlew.bat
├── README.md                    # 各サンプルの説明と実行方法
├── renovate.json
├── .github/workflows/ci.yml
└── pure/
    ├── quickstart/              # FS + H2(mem)
    ├── s3-postgres/             # MinIO + Postgres（docker compose）
    │   └── compose.yaml
    ├── lifecycle/               # FS + H2(mem)
    └── multi-attachment/        # FS + H2(mem)
```

各モジュールは Kotlin JVM + `application` プラグイン。`mainClass` を設定し
`./gradlew :pure:<name>:run` で実行可能にする。

## 依存方針

- aktive-storage は **Maven Central の公開版 0.0.2** を BOM 経由で取得（ユーザーの実使用と同じ形）。
- バージョンは本体 `gradle/libs.versions.toml` と整合させる。
- JDK は本体に合わせ 21 をターゲット（toolchain）。ローカルの実行環境は JDK 25 でも可。

バージョンカタログ（`gradle/libs.versions.toml`）に置くもの:

| 項目 | バージョン |
|---|---|
| kotlin | 2.4.0 |
| coroutines | 1.11.0 |
| kotlinx-io | 0.9.0 |
| aktive-storage (BOM) | 0.0.2 |
| aws sdk kotlin (s3) | 1.6.91 |
| h2 | 2.4.240 |
| postgresql | 42.7.x |

モジュール別依存:

- 共通: `platform("net.bright-room.aktive-storage:bom")` + `core` +
  `metadata-exposed-jdbc` + `kotlinx-coroutines-core` + `kotlinx-io-core`
- FS 系（quickstart / lifecycle / multi-attachment）: `storage-fs` + `runtimeOnly(h2)`
- S3 系（s3-postgres）: `storage-s3` + `aws.sdk.kotlin:s3` + `runtimeOnly(postgresql)`

## 各サンプルの内容

すべて `runBlocking` な `main()` で、各ステップを標準出力にナレーションする。コードコメントは
本体リポジトリのスタイルに合わせ日本語、ログは簡潔に。

### pure/quickstart（FS + H2(mem)）

最小構成。外部依存ゼロで `./gradlew :pure:quickstart:run` だけで完結。

1. `FilesystemStorageService(Path("uploads"))` + `ExposedMetadataStore(H2 in-mem)` +
   `HmacReferenceSigner` で `AktiveStorage` を組み立て
2. `User#42` の `avatar` にバイト列を `attach`
3. `signedReference(blob, 5.minutes)` でトークン発行
4. `resolveForDelivery(token)` → `Delivery.Proxy` を受け、ストリームを読み出してバイト一致・
   サイズを出力

### pure/s3-postgres（MinIO + Postgres / docker compose）

presigned redirect 配信の本番想定構成。

- `compose.yaml`: minio + postgres（healthcheck 付き）
- `main()`:
  1. `S3Client`（path-style, static creds, `endpointUrl=localhost:9000`）を構築し、バケットを
     作成（無ければ）
  2. `ExposedMetadataStore(Postgres)` + `S3StorageService(client, bucket)`
  3. `attach` → `signedReference` → `resolveForDelivery` → `Delivery.Redirect`
  4. presigned URL を `HttpURLConnection` で GET し、取得バイトが一致することを出力
- モジュール README: `docker compose up -d` → `./gradlew :pure:s3-postgres:run` の手順
- CI ではビルド（コンパイル）のみ。実行（docker 必要）はしない。

### pure/lifecycle（FS + H2(mem)）

`detach` の削除セマンティクスを示す（0.0.2 の範囲）。

1. `attach` 後 `detach(purgeBlob=true)` → `blobOf` が `null`（実体も削除）
2. 別の添付を `detach(purgeBlob=false)` → 添付は外れるが Blob は残る（孤立。`blobOf` はまだ取得可）
3. レコードの全添付を `attachments` で列挙して `detach(purgeBlob=true)` を回し、手動で一括
   クリーンアップ（`attachments` が空になることを確認）

> `reclaimUnattached`（孤立 Blob の GC）と `purgeRecord` は 0.0.2 に無いため使わない。

### pure/multi-attachment（FS + H2(mem)）

複数添付と署名配信の検証。

1. has-one: `avatar` を 1 つ `attach`
2. has-many: `documents` に複数 `attach` し `attachments(record, "documents")` で一覧
3. 署名配信の検証:
   - 正常トークン → `resolveForDelivery` が配信を返す
   - 期限切れトークン → `null`
   - 改ざんトークン → `null`

## CI（`.github/workflows/ci.yml`）

目的は限定的: **Renovate の依存更新で全サンプルがビルドできなくなるのを検知する**こと。
Spotless / ABI / publish などライブラリ固有のジョブは入れない。

- トリガ: `pull_request` と `push`(main)
- `permissions: contents: read`、`concurrency` で PR はキャンセル可
- 単一ジョブ `check`:
  - `actions/checkout@df4cb1c069e1874edd31b4311f1884172cec0e10 # v6.0.3`
  - `actions/setup-java@be666c2fcd27ec809703dec50e508c2fdc7f6654 # v5.2.0`（temurin / 21）
  - `gradle/actions/setup-gradle@3f131e8634966bd73d06cc69884922b02e6faf92 # v6.2.0`
  - `./gradlew build`（全 `pure:*` をコンパイル & アセンブル。s3-postgres はコンパイルのみで
    docker 不要）

アクションのバージョン / pinned SHA は本体リポジトリ `bright-room/aktive-storage` を踏襲。

## Renovate（`renovate.json`）

本体設定を踏襲し、基本 automerge。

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

- minor/patch は automerge、major のみ手動。
- automerge は CI の `build` がグリーンであることが前提。

## 検証

- quickstart / lifecycle / multi-attachment: 外部依存ゼロ。`./gradlew :pure:<name>:run` で
  決定的な出力が得られることを目視＆出力チェック。
- s3-postgres: `docker compose up -d` 後に `run` し、HTTP GET でバイト一致を確認。CI では
  `./gradlew build` のコンパイル成功を確認。
- 全体: `./gradlew build` が成功すること。

## トレードオフ / 補足

- S3 サンプルは「手動 compose」方式で最小依存。`run` 一発で完結させたい場合は Testcontainers
  版に切替も可能だが、今回は compose で進める。
- CI は意図的に最小。lint/format はサンプル品質より依存健全性の検知を優先。
