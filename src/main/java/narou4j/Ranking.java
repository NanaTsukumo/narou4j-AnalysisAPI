package narou4j;

import narou4j.entities.NovelRank;
import narou4j.enums.RankingType;
import narou4j.network.NarouApiClient;

import java.io.IOException;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * 「小説家になろう」のランキング情報を取得するクラス.
 * <p>
 * 日間、週間、月間、四半期のランキング情報を取得できます。
 * また、特定小説の過去のランクイン履歴も取得可能です。
 * </p>
 */
public class Ranking extends GetParameter4Ranking {

    /** なろうAPIとのHTTP通信を行うクライアント */
    private NarouApiClient client;

    /**
     * コンストラクタ.
     * <p>
     * デフォルトでJSON形式での出力とgzip圧縮レベル5を設定します。
     * </p>
     */
    public Ranking() {
        params.put("out", "json");
        setGzip(5);
    }

    /**
     * 指定されたランキングタイプ{@link RankingType}({@link NovelRank})で最新のランキングを取得します．
     * <p>
     * 最新のランキング取得に失敗した場合、自動的に前回のランキング取得をリトライします。
     * （日間: 前日、週間: 前週、月間: 前月、四半期: 前四半期）
     * </p>
     *
     * @param type RankingType
     * @return NovelRank list
     */
    public List<NovelRank> getRanking(RankingType type) throws IOException {
        client = new NarouApiClient();
        try {
            String typeString = Utils.getRankingType2String(type, new Date());
            params.put("rtype", typeString);
            return Utils.response2Json4Ranking(client.getRanking(params), isGzip);
        } catch (IOException e) {
            // 最新のランキングが取得できなかった場合、前回のランキングを取得
            Calendar cal = Calendar.getInstance();
            e.printStackTrace();
            cal.setTime(new Date());
            switch (type) {
                case DAILY: {
                    cal.add(Calendar.DAY_OF_MONTH, -1);
                    break;
                }
                case WEEKLY: {
                    cal.add(Calendar.DAY_OF_MONTH, -7);
                    break;
                }
                case MONTHLY: {
                    cal.add(Calendar.MONTH, -1);
                    break;
                }
                case QUARTET: {
                    cal.add(Calendar.MONTH, -3);
                }
            }

            String typeString = Utils.getRankingType2String(type, cal.getTime());
            params.put("rtype", typeString);
            return Utils.response2Json4Ranking(client.getRanking(params), isGzip);
        }
    }

    /**
     * 指定されたランキングタイプ{@link RankingType}({@link NovelRank})で指定日時時点のランキングを取得します．
     *
     * @param type RankingType
     * @param date Date
     * @return NovelRank list
     */
    public List<NovelRank> getRanking(RankingType type, Date date) throws IOException {
        client = new NarouApiClient();
        params.put("rtype", Utils.getRankingType2String(type, date));
        return Utils.response2Json4Ranking(client.getRanking(params), isGzip);
    }

    /**
     * 指定された小説コードの過去のランクイン情報を取得します
     *
     * @param ncode String 小説コード
     * @return NovelRank list 過去の各ランクイン情報のリスト {@link NovelRank}
     */
    public List<NovelRank> getRankinDetail(String ncode) throws IOException {
        client = new NarouApiClient();
        params.put("ncode", ncode);
        return Utils.response2Json4Ranking(client.getRankinDetail(params), isGzip);
    }
}
