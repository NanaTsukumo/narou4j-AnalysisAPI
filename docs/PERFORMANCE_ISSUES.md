# パフォーマンス問題と改善策

## 現状の問題点

narou4j-AnalysisAPIを使用してなろうAPIから情報を取得する際、以下のパフォーマンス問題が確認されています。

---

## 問題1: HTTPクライアントの再利用なし

### 現状

**問題箇所**: `Narou.java` および `Ranking.java`

```java
public List<Novel> getNovels() throws IOException {
    client = new NarouApiClient();  // ← 毎回新規作成
    setAllParams();
    return Utils.response2Json4Novel(client.getNovels(params), isGzip);
}

public Novel getNovel(String ncode) throws IOException {
    client = new NarouApiClient();  // ← 毎回新規作成
    params.put("ncode", ncode);
    setAllParams();
    // ...
}
```

### 影響

- メソッドを呼ぶたびに新しい `NarouApiClient` インスタンスが作成される
- `NarouApiClient` の中で `OkHttpClient` も毎回新規作成される
- コネクションプールが利用されない
- TCPコネクションの確立・破棄のオーバーヘッドが毎回発生

### 改善策

**コンストラクタでクライアントを1度だけ初期化する**:

```java
public class Narou extends GetParameter4Narou {
    private NarouApiClient client;

    public Narou() {
        params.put("out", "json");
        setGzip(5);
        this.client = new NarouApiClient();  // ← コンストラクタで初期化
    }

    public List<Novel> getNovels() throws IOException {
        // client = new NarouApiClient(); ← この行を削除
        setAllParams();
        return Utils.response2Json4Novel(client.getNovels(params), isGzip);
    }
}
```

**期待される効果**:
- コネクションの再利用により、API呼び出しが高速化
- メモリ使用量の削減

---

## 問題2: OkHttpClientの設定不足

### 現状

**問題箇所**: `NarouApiClient.java`

```java
public class NarouApiClient {
    private OkHttpClient client = new OkHttpClient();  // ← デフォルト設定
}
```

### 影響

- タイムアウト設定がデフォルト値（10秒）
- コネクションプールの設定が最適化されていない
- リトライ処理がない
- 長時間かかるリクエスト（本文取得など）でタイムアウトの可能性

### 改善策

**OkHttpClientを適切に設定する**:

```java
import okhttp3.ConnectionPool;
import java.util.concurrent.TimeUnit;

public class NarouApiClient {
    private OkHttpClient client;

    public NarouApiClient() {
        this.client = new OkHttpClient.Builder()
            // タイムアウト設定
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)

            // コネクションプール設定
            .connectionPool(new ConnectionPool(5, 5, TimeUnit.MINUTES))

            // リトライ設定
            .retryOnConnectionFailure(true)

            .build();
    }
}
```

**期待される効果**:
- 適切なタイムアウト設定により、応答待ち時間を最適化
- コネクションプールにより、複数リクエストの高速化
- 一時的なネットワークエラーからの自動復旧

---

## 問題3: 複数ページの逐次取得

### 現状

**問題箇所**: `Narou.java` の `getNovelBodyAll()` メソッド

```java
public List<NovelBody> getNovelBodyAll(String ncode) throws IOException {
    ArrayList<NovelBody> list = new ArrayList<>(getNovelTable(ncode));
    for (NovelBody body : list) {
        if (!body.isChapter()) {
            // ← 1ページずつ順番に取得（同期的）
            body.setBody(getNovelBody(ncode, body.getPage()).getBody());
        }
    }
    return list;
}
```

### 影響

**例**: 100話ある小説の場合

- 100回のHTTPリクエストが逐次的に実行される
- 1リクエスト平均500msの場合、合計50秒かかる
- ネットワークレイテンシが累積される

### 改善策

**並列処理を導入する**:

```java
import java.util.concurrent.*;
import java.util.stream.Collectors;

public List<NovelBody> getNovelBodyAll(String ncode) throws IOException {
    ArrayList<NovelBody> list = new ArrayList<>(getNovelTable(ncode));

    // ExecutorServiceを使用した並列処理
    ExecutorService executor = Executors.newFixedThreadPool(10);

    try {
        List<Future<NovelBody>> futures = list.stream()
            .filter(body -> !body.isChapter())
            .map(body -> executor.submit(() -> {
                body.setBody(getNovelBody(ncode, body.getPage()).getBody());
                return body;
            }))
            .collect(Collectors.toList());

        // 全てのリクエストが完了するまで待機
        for (Future<NovelBody> future : futures) {
            future.get();
        }
    } catch (InterruptedException | ExecutionException e) {
        throw new IOException("Failed to fetch novel bodies in parallel", e);
    } finally {
        executor.shutdown();
    }

    return list;
}
```

**期待される効果**:
- 100話の小説の取得時間が50秒→約5秒に短縮（10倍高速化）
- サーバー負荷に配慮しつつ、並列度を調整可能

---

## 問題4: キャッシュ機能の欠如

### 現状

同じ小説を何度も取得する場合、毎回APIにリクエストが送信される。

### 影響

- 不要なネットワーク通信が発生
- APIサーバーへの負荷が増加
- レスポンス時間の無駄

### 改善策

**簡易的なキャッシュ機構を導入する**:

```java
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public class NovelCache {
    private static class CacheEntry {
        Novel novel;
        long timestamp;

        CacheEntry(Novel novel) {
            this.novel = novel;
            this.timestamp = System.currentTimeMillis();
        }

        boolean isExpired(long ttlMillis) {
            return System.currentTimeMillis() - timestamp > ttlMillis;
        }
    }

    private ConcurrentHashMap<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private long ttlMillis = TimeUnit.MINUTES.toMillis(10); // 10分間有効

    public Novel get(String ncode) {
        CacheEntry entry = cache.get(ncode);
        if (entry != null && !entry.isExpired(ttlMillis)) {
            return entry.novel;
        }
        return null;
    }

    public void put(String ncode, Novel novel) {
        cache.put(ncode, new CacheEntry(novel));
    }
}
```

**使用例**:

```java
public class Narou extends GetParameter4Narou {
    private NovelCache cache = new NovelCache();

    public Novel getNovel(String ncode) throws IOException {
        // キャッシュチェック
        Novel cached = cache.get(ncode);
        if (cached != null) {
            return cached;
        }

        // APIから取得
        client = new NarouApiClient();
        params.put("ncode", ncode);
        setAllParams();

        List<Novel> novels = Utils.response2Json4Novel(client.getNovels(params), isGzip);
        Novel novel = novels.get(novels.size() - 1);

        // キャッシュに保存
        cache.put(ncode, novel);
        return novel;
    }
}
```

**期待される効果**:
- 同じ小説の再取得が瞬時に完了
- APIサーバーへの負荷軽減

---

## 問題5: 非効率的なデータ取得

### 現状

**問題箇所**: `Narou.java` の `getNovelsAll()` メソッド

```java
public List<Novel> getNovelsAll() throws IOException {
    List<Novel> novels = getNovels();
    novels.remove(0);  // ← 最初の要素は統計情報なので削除
    for (Novel novel : novels) {
        novel = getNovelAll(novel.getNcode());  // ← この代入は効果がない
    }
    return novels;
}
```

### 影響

- `novel = getNovelAll(novel.getNcode())` の代入結果がリストに反映されない
- 実際には本文が取得されずに返される（バグ）

### 改善策

**正しく代入する**:

```java
public List<Novel> getNovelsAll() throws IOException {
    List<Novel> novels = getNovels();
    novels.remove(0);

    for (int i = 0; i < novels.size(); i++) {
        novels.set(i, getNovelAll(novels.get(i).getNcode()));
    }

    return novels;
}
```

または、**並列処理で高速化**:

```java
public List<Novel> getNovelsAll() throws IOException {
    List<Novel> novels = getNovels();
    novels.remove(0);

    ExecutorService executor = Executors.newFixedThreadPool(5);

    try {
        List<Future<Novel>> futures = novels.stream()
            .map(novel -> executor.submit(() -> getNovelAll(novel.getNcode())))
            .collect(Collectors.toList());

        List<Novel> result = new ArrayList<>();
        for (Future<Novel> future : futures) {
            result.add(future.get());
        }

        return result;
    } catch (InterruptedException | ExecutionException e) {
        throw new IOException("Failed to fetch novels in parallel", e);
    } finally {
        executor.shutdown();
    }
}
```

**期待される効果**:
- バグ修正により、正しく本文が取得される
- 並列処理により、複数小説の取得が高速化

---

## 問題6: レート制限への対応不足

### 現状

APIサーバーがレート制限（例: 1秒間に10リクエストまで）を設けている場合、エラーが発生する可能性がある。

### 影響

- 大量リクエスト時にAPIエラー（HTTP 429 Too Many Requests）
- リトライ処理がないため、データ取得失敗

### 改善策

**RateLimiterを導入する**:

```java
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public class RateLimiter {
    private final Semaphore semaphore;
    private final long intervalMillis;

    public RateLimiter(int requestsPerSecond) {
        this.semaphore = new Semaphore(requestsPerSecond);
        this.intervalMillis = 1000 / requestsPerSecond;
    }

    public void acquire() throws InterruptedException {
        semaphore.acquire();
        new Thread(() -> {
            try {
                Thread.sleep(intervalMillis);
                semaphore.release();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }
}
```

**使用例**:

```java
public class NarouApiClient {
    private OkHttpClient client;
    private RateLimiter rateLimiter = new RateLimiter(5); // 1秒間に5リクエスト

    private Response enqueue(HttpUrl.Builder builder) throws IOException {
        try {
            rateLimiter.acquire();
        } catch (InterruptedException e) {
            throw new IOException("Rate limiter interrupted", e);
        }

        Request request = new Request.Builder()
                .url(builder.build())
                .get().build();

        Call call = client.newCall(request);
        return call.execute();
    }
}
```

**期待される効果**:
- APIのレート制限を遵守
- 安定した大量データ取得が可能

---

## パフォーマンス改善のまとめ

### 優先度別の改善項目

| 優先度 | 改善項目 | 期待される効果 | 実装難易度 |
|-------|---------|--------------|----------|
| **高** | HTTPクライアントの再利用 | 中程度の高速化 | 低 |
| **高** | OkHttpClientの最適設定 | 安定性向上 | 低 |
| **高** | 複数ページの並列取得 | 大幅な高速化（10倍） | 中 |
| **中** | キャッシュ機構の導入 | 再取得の高速化 | 中 |
| **中** | レート制限への対応 | 安定性向上 | 中 |
| **低** | getNovelsAll()のバグ修正 | 機能修正 | 低 |

### 改善後の期待性能

**例**: 100話の小説の全本文取得

- **改善前**: 約50秒（逐次処理、毎回新規コネクション）
- **改善後**: 約5秒（並列処理、コネクション再利用）

→ **約10倍の高速化**

### 実装時の注意点

1. **並列度の調整**: APIサーバーに過度な負荷をかけないよう、同時リクエスト数を適切に設定（推奨: 5～10）
2. **エラーハンドリング**: 並列処理時のエラー処理を適切に実装
3. **タイムアウト設定**: 本文取得など時間がかかる処理には十分なタイムアウトを設定
4. **キャッシュの有効期限**: データの鮮度を保つため、適切なTTLを設定（推奨: 5～30分）

---

## 参考資料

### OkHttp公式ドキュメント
- [OkHttp - Connections](https://square.github.io/okhttp/4.x/okhttp/okhttp3/-ok-http-client/)
- [OkHttp - Connection Pool](https://square.github.io/okhttp/4.x/okhttp/okhttp3/-connection-pool/)

### Java並列処理
- [ExecutorService](https://docs.oracle.com/javase/8/docs/api/java/util/concurrent/ExecutorService.html)
- [CompletableFuture](https://docs.oracle.com/javase/8/docs/api/java/util/concurrent/CompletableFuture.html)

### APIのベストプラクティス
- レート制限の遵守
- キャッシュの活用
- 並列リクエストの適切な制御
