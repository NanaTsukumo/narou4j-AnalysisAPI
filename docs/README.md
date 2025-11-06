# narou4j-AnalysisAPI

## プロジェクト概要

**narou4j** は、日本最大級の小説投稿サイト「小説家になろう」の公式APIをJavaから簡単に利用するためのラッパーライブラリです。

### 主な機能

- **小説検索**: キーワード、ジャンル、文字数などの条件で小説を検索
- **ランキング取得**: 日間・週間・月間・四半期のランキング情報を取得
- **小説本文取得**: 小説の目次と本文を取得
- **詳細フィルタリング**: R15、BL、GL、異世界転生などのタグでフィルタリング
- **データ形式**: JSON形式でのデータ取得（gzip圧縮対応）

---

## アーキテクチャ

### パッケージ構成

```
narou4j/
├── network/              # HTTP通信層
│   ├── NarouApiClient.java    # OkHttpを使用したAPIクライアント
│   └── NarouUrlBuilder.java   # URLビルダー
│
├── entities/             # データモデル層
│   ├── Novel.java             # 小説情報
│   ├── NovelBody.java         # 小説本文と目次
│   └── NovelRank.java         # ランキング情報
│
├── enums/                # 列挙型定義
│   ├── OfParam.java           # 出力パラメータ
│   ├── OutputOrder.java       # ソート順序
│   ├── NovelType.java         # 小説タイプ
│   ├── NovelGenre.java        # ジャンル（詳細）
│   ├── NovelBigGenre.java     # ジャンル（大分類）
│   ├── RankingType.java       # ランキング種別
│   ├── SearchWordTarget.java  # 検索対象
│   └── UploadAt.java          # 掲載日時
│
├── exception/            # カスタム例外
│   ├── NarouDuplicateException.java
│   └── NarouOutOfRangeException.java
│
└── ビジネスロジック層
    ├── Narou.java                   # 小説検索メインクラス
    ├── Ranking.java                 # ランキング検索クラス
    ├── GetParameter4Narou.java      # 小説検索パラメータビルダー
    ├── GetParameter4Ranking.java    # ランキング検索パラメータビルダー
    └── Utils.java                   # ユーティリティ
```

### 技術スタック

| 技術 | バージョン | 用途 |
|-----|----------|------|
| **Java** | 1.7+ | プログラミング言語 |
| **Gradle** | - | ビルドツール |
| **OkHttp** | 3.2.0 | HTTP通信 |
| **Jackson** | 2.7.0 | JSON処理 |
| **Jsoup** | 1.9.1 | HTML解析 |

---

## データフロー

### 1. 小説検索フロー

```
ユーザーコード
    ↓
Narou.setSearchWord("なろう")
Narou.setLim(50)
    ↓
GetParameter4Narou（パラメータ構築）
    ↓
NarouApiClient.getNovels()
    ↓
NarouUrlBuilder（URL生成）
    ↓
OkHttpClient（HTTP GET実行）
    ↓
api.syosetu.com/novelapi/api/
    ↓
Response（JSON gzip圧縮）
    ↓
Utils.response2Json4Novel()
    ↓
Jackson ObjectMapper（JSON→オブジェクト）
    ↓
List<Novel>（結果）
```

### 2. 小説本文取得フロー

```
Narou.getNovelBodyAll("N1234567")
    ↓
1. 目次取得
   ncode.syosetu.com/N1234567/
   ↓ HTML
   Jsoup でパース
   ↓
   List<NovelBody>（ページ情報）
    ↓
2. 各ページの本文取得（ループ）
   for each page:
     ncode.syosetu.com/N1234567/[page]/
     ↓ HTML
     Jsoup でパース、整形
     ↓
     NovelBody.setBody()
    ↓
List<NovelBody>（全本文）
```

---

## 主要なクラスと役割

### Narou.java（メインクラス）

**役割**: 小説検索と本文取得のメインインターフェース

**主要メソッド**:

```java
// 小説検索
List<Novel> getNovels() throws IOException

// 特定小説取得
Novel getNovel(String ncode) throws IOException

// 目次取得
List<NovelBody> getNovelTable(String ncode) throws IOException

// 本文取得（1ページ）
NovelBody getNovelBody(String ncode, int page) throws IOException

// 本文全取得
List<NovelBody> getNovelBodyAll(String ncode) throws IOException

// 小説全情報取得（メタデータ+本文）
Novel getNovelAll(String ncode) throws IOException
```

**使用例**:

```java
Narou narou = new Narou();
narou.setSearchWord("異世界");
narou.setGenre(NovelGenre.FANTASY_HIGH);
narou.setLim(100);
narou.setOrder(OutputOrder.TOTAL_POINT);

List<Novel> novels = narou.getNovels();
for (Novel novel : novels) {
    System.out.println(novel.getTitle());
}
```

### Ranking.java（ランキングクラス）

**役割**: ランキング情報の取得

**主要メソッド**:

```java
// 最新ランキング取得
List<NovelRank> getRanking(RankingType type) throws IOException

// 指定日のランキング取得
List<NovelRank> getRanking(RankingType type, Date date) throws IOException

// 小説のランクイン履歴取得
List<NovelRank> getRankinDetail(String ncode) throws IOException
```

**使用例**:

```java
Ranking ranking = new Ranking();
List<NovelRank> dailyRanks = ranking.getRanking(RankingType.DAILY);

for (NovelRank rank : dailyRanks) {
    System.out.println(rank.getRank() + "位: " + rank.getNcode());
}
```

### GetParameter4Narou.java（パラメータビルダー）

**役割**: 検索条件の設定とクエリパラメータ構築

**主要な設定メソッド**:

- **検索条件**: `setSearchWord()`, `setNotWord()`, `setSearchTarget()`
- **ジャンル**: `setGenre()`, `setBigGenre()`, `setNotGenre()`
- **コンテンツフラグ**: `setR15()`, `setBl()`, `setGl()`, `setTensei()`, `setTenni()`
- **数値フィルタ**: `setCharacterLength()`, `setReadTime()`, `setConversationRate()`
- **出力制御**: `setLim()`, `setSt()`, `setOrder()`, `setGzip()`

### NarouApiClient.java（HTTP通信）

**役割**: OkHttpを使用したHTTPリクエスト実行

**エンドポイント**:

| API | URL | 用途 |
|-----|-----|------|
| 小説検索 | `http://api.syosetu.com/novelapi/api/` | 小説情報取得 |
| ランキング | `http://api.syosetu.com/rank/rankget/` | ランキング取得 |
| ランキング詳細 | `http://api.syosetu.com/rank/rankin/` | ランクイン履歴 |
| 小説目次 | `http://ncode.syosetu.com/[ncode]/` | 目次HTML |
| 小説本文 | `http://ncode.syosetu.com/[ncode]/[page]/` | 本文HTML |

### Utils.java（ユーティリティ）

**役割**: 共通処理の提供

**主要機能**:
- JSON→Novelオブジェクト変換
- JSON→NovelRankオブジェクト変換
- gzip解凍処理
- ランキング日付計算（週間は火曜日基準、月間は1日基準）

---

## エンティティクラス

### Novel.java

**主要フィールド**:

```java
private String ncode;           // 小説コード（例: N1234AB）
private String title;           // タイトル
private String writer;          // 作者名
private String story;           // あらすじ
private NovelGenre genre;       // ジャンル
private int numberOfChar;       // 文字数
private int time;               // 読了時間（分）
private int allPoint;           // 総合評価点
private int favCount;           // ブックマーク数
private int reviewCount;        // レビュー数
private String firstUploadDate; // 初回掲載日
private String lastUploadDate;  // 最終掲載日
private int novelType;          // 1:連載, 2:短編
private int isNovelContinue;    // 0:完結, 1:連載中
private List<NovelBody> bodies; // 本文データ
```

### NovelBody.java

```java
private String ncode;     // 小説コード
private String title;     // 話タイトル
private int page;         // ページ番号
private String body;      // 本文（HTML整形済み）
private boolean isChapter; // 章見出しフラグ
```

### NovelRank.java

```java
private String ncode;           // 小説コード
private RankingType rankingType; // ランキング種別
private Date date;              // ランキング日
private int rank;               // 順位
private int pt;                 // ポイント
```

---

## デザインパターン

### 1. Builder パターン

- `GetParameter4Narou` - 検索パラメータの構築
- `NarouUrlBuilder` - URL構築

### 2. DTO (Data Transfer Object) パターン

- `Novel`, `NovelBody`, `NovelRank` - データ転送用オブジェクト

### 3. Wrapper パターン

- `NarouApiClient` - OkHttpClientのラッパー

### 4. Strategy パターン

- 複数のAPIエンドポイントに対応する戦略的なメソッド実装

---

## データ処理の特徴

### 1. gzip圧縮対応

デフォルトでgzip圧縮レベル5を使用し、転送量を削減:

```java
public Narou() {
    params.put("out", "json");
    setGzip(5);  // デフォルト
}
```

### 2. Jacksonによる自動マッピング

```java
@JsonIgnoreProperties(ignoreUnknown=true)
public class Novel implements Serializable {
    @JsonProperty("general_firstup")
    private String firstUploadDate;
    // ...
}
```

### 3. HTMLパースと整形

Jsoupを使用してHTMLから本文を抽出し、rubyタグなどを除去:

```java
String body = element.html();
body = body
    .replaceAll("<ruby>", "")
    .replaceAll("</ruby>", "")
    .replaceAll("<rb>", "")
    .replaceAll("</rb>", "");
```

---

## 使用例

### 例1: キーワード検索

```java
Narou narou = new Narou();
narou.setSearchWord("魔法");
narou.setGenre(NovelGenre.FANTASY_HIGH);
narou.setLim(50);
narou.setOrder(OutputOrder.BOOKMARK_COUNT);

List<Novel> novels = narou.getNovels();
```

### 例2: 小説本文取得

```java
Narou narou = new Narou();
Novel novel = narou.getNovel("N1234AB");
List<NovelBody> bodies = narou.getNovelBodyAll("N1234AB");

for (NovelBody body : bodies) {
    if (body.isChapter()) {
        System.out.println("章: " + body.getTitle());
    } else {
        System.out.println("  話: " + body.getTitle());
        System.out.println(body.getBody());
    }
}
```

### 例3: ランキング取得

```java
Ranking ranking = new Ranking();
List<NovelRank> weeklyRanks = ranking.getRanking(RankingType.WEEKLY);

for (NovelRank rank : weeklyRanks) {
    System.out.println(rank.getRank() + "位: " +
        rank.getNcode() + " (" + rank.getPt() + "pt)");
}
```

---

## ライセンス

Apache License 2.0

---

## 参考リンク

- [小説家になろう](https://syosetu.com/)
- [なろうAPI仕様](https://dev.syosetu.com/man/api/)
