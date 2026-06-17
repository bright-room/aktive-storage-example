# s3-postgres サンプル

MinIO（S3 互換）+ PostgreSQL を使い、presigned redirect で配信する例。

## 実行

```bash
# リポジトリのルートで依存サービスを起動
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
