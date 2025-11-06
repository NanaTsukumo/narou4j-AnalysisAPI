package narou4j.network;

import narou4j.Narou;
import okhttp3.*;

import java.io.IOException;
import java.util.Map;

/**
 * なろうAPIへのHTTPリクエストを実行するクライアントクラス.
 * <p>
 * OkHttpClientを使用して、小説検索、ランキング取得、
 * 小説本文取得などのHTTP通信を行います。
 * </p>
 * <p>
 * 注意: 現在の実装では、OkHttpClientのインスタンスが
 * デフォルト設定で使用されており、コネクションプールや
 * タイムアウトなどの最適化は行われていません。
 * </p>
 */
public class NarouApiClient {

    /** HTTPリクエストを実行するOkHttpClientインスタンス */
    private OkHttpClient client = new OkHttpClient();

    /**
     * 小説を指定されたパラメータで取得する．
     *
     * @param params 指定するパラメータのHashMap
     * @return HTTP通信のレスポンス {@link Response}
     */
    public Response getNovels(Map<String, String> params) throws IOException {
        HttpUrl.Builder builder = NarouUrlBuilder.buildApiUrl();
        for (String key : params.keySet()) {
            builder.addQueryParameter(key, params.get(key));
        }

        return enqueue(builder);
    }

    /**
     * ランキングを指定されたパラメータで取得する．
     *
     * @param params 指定するパラメータのHashMap
     * @return HTTP通信のレスポンス {@link Response}
     */
    public Response getRanking(Map<String, String> params) throws IOException {
        HttpUrl.Builder builder = NarouUrlBuilder.buildRankingUrl();
        for (String key : params.keySet()) {
            builder.addQueryParameter(key, params.get(key));
        }

        return enqueue(builder);
    }

    /**
     * ランキングを指定されたパラメータで取得する．
     *
     * @param params 指定するパラメータのHashMap
     * @return HTTP通信のレスポンス {@link Response}
     */
    public Response getRankinDetail(Map<String, String> params) throws IOException {
        HttpUrl.Builder builder = NarouUrlBuilder.buildRankinDetail();
        for (String key : params.keySet()) {
            builder.addQueryParameter(key, params.get(key));
        }

        return enqueue(builder);
    }

    /**
     * 小説の目次ページを取得
     *
     * @param ncode String 小説コード
     * @return HTTP通信のレスポンス {@link Response}
     */
    public Response getNovelTable(String ncode) throws IOException {
        return enqueue(NarouUrlBuilder.buildNovelTableUrl(ncode));
    }

    /**
     * 指定した小説の指定したページの本文を取得する
     *
     * @param ncode String 小説コード
     * @param page int ページ番号
     * @return Response HTTP通信のレスポンス {@link Response}
     */
    public Response getNovelBody(String ncode, int page) throws IOException {
        return enqueue(NarouUrlBuilder.buildNovelTableUrl(ncode).addPathSegment(String.valueOf(page)));
    }

    /**
     * HTTP GETリクエストを同期的に実行します.
     * <p>
     * 指定されたURLビルダーからURLを構築し、
     * HTTP GETリクエストを実行してレスポンスを返します。
     * </p>
     *
     * @param builder HttpUrl.Builder URLビルダー
     * @return Response HTTPレスポンス
     * @throws IOException 通信エラーが発生した場合
     */
    private Response enqueue(HttpUrl.Builder builder) throws IOException {
        Request request = new Request.Builder()
                .url(builder.build())
                .get().build();

        Call call = client.newCall(request);
        // 同期的にリクエストを実行
        return call.execute();
    }
}
