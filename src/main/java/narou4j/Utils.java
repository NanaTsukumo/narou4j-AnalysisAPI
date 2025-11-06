package narou4j;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import narou4j.entities.Novel;
import narou4j.entities.NovelRank;
import narou4j.enums.RankingType;
import okhttp3.Response;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;
import java.util.zip.GZIPInputStream;

/**
 * APIレスポンスの変換や日付計算などのユーティリティクラス.
 * <p>
 * HTTP ResponseのJSON変換、gzip解凍、ランキング日付計算などの
 * 共通処理を提供します。
 * </p>
 */
class Utils {

    /**
     * 小説検索APIのレスポンスをNovelオブジェクトのリストに変換します.
     * <p>
     * JacksonのObjectMapperを使用してJSON文字列をパースし、
     * Novelオブジェクトのリストにマッピングします。
     * </p>
     *
     * @param response HTTP Response
     * @param isGzip gzip圧縮されているかどうか
     * @return Novel オブジェクトのリスト
     * @throws IOException JSON解析エラーまたはI/Oエラー
     */
    static List<Novel> response2Json4Novel(Response response, boolean isGzip) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        String str = getBodyString(response, isGzip);

        List<Novel> novels = mapper.readValue(str, new TypeReference<List<Novel>>() {});
        return novels;
    }

    /**
     * ランキングAPIのレスポンスをNovelRankオブジェクトのリストに変換します.
     *
     * @param response HTTP Response
     * @param isGzip gzip圧縮されているかどうか
     * @return NovelRank オブジェクトのリスト
     * @throws IOException JSON解析エラーまたはI/Oエラー
     */
    static List<NovelRank> response2Json4Ranking(Response response, boolean isGzip) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        String str =  getBodyString(response, isGzip);

        List<NovelRank> rankings = mapper.readValue(str, new TypeReference<List<NovelRank>>() { });
        return rankings;
    }

    /**
     * HTTPレスポンスのボディを文字列として取得します.
     * <p>
     * gzipフラグがtrueの場合、GZIPInputStreamを使用して解凍します。
     * falseの場合は、そのまま文字列として取得します。
     * </p>
     *
     * @param response HTTP Response
     * @param isGzip gzip圧縮されているかどうか
     * @return レスポンスボディの文字列
     * @throws IOException I/Oエラー
     */
    private static String getBodyString(Response response, boolean isGzip) throws IOException {
//        try {
//            String string = response.body().string();
//            System.out.println(string);
//        } catch (IOException e) {
//            e.printStackTrace();
//        }

        if (isGzip) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(new GZIPInputStream(response.body().byteStream())))) {

                StringBuilder builder = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    builder.append(line);
                }

                return builder.toString();
            }
        }
        else {
            return  response.body().string();
        }
    }

    /**
     * 指定日付が含まれる週の火曜日を文字列形式で返します.
     * <p>
     * 週間ランキングは火曜日を基準日として計算されるため、
     * この処理が必要です。タイムゾーンはAsia/Tokyoを使用します。
     * </p>
     *
     * @param date 基準となる日付
     * @return yyyyMMdd形式の火曜日の日付文字列
     */
    static String day2ThuesDay(Date date) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeZone(TimeZone.getTimeZone("Asia/Tokyo"));
        calendar.setTime(date);

        int week = calendar.get(Calendar.DAY_OF_WEEK);
        if (week == Calendar.MONDAY || week == Calendar.SUNDAY) {
            week += 7;
        }
        calendar.add(Calendar.DAY_OF_MONTH,  -week);
        calendar.add(Calendar.DAY_OF_MONTH, Calendar.TUESDAY);
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMdd");
        return format.format(calendar.getTime());
    }

    /**
     * 指定日付が含まれる月の1日を文字列形式で返します.
     * <p>
     * 月間・四半期ランキングは月初を基準日として計算されるため、
     * この処理が必要です。タイムゾーンはAsia/Tokyoを使用します。
     * </p>
     *
     * @param date 基準となる日付
     * @return yyyyMMdd形式の月初の日付文字列
     */
    static String day2MonthOne(Date date) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeZone(TimeZone.getTimeZone("Asia/Tokyo"));
        calendar.setTime(date);

        int day = calendar.get(Calendar.DAY_OF_MONTH);
        calendar.add(Calendar.DAY_OF_MONTH, -day +1);
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMdd");
        return format.format(calendar.getTime());
    }

    /**
     * ランキング種別と日付からAPIリクエスト用の文字列を生成します.
     * <p>
     * 形式: yyyyMMdd-[d/w/m/q]
     * 例: 20231201-d (日間), 20231201-w (週間)
     * </p>
     *
     * @param type ランキング種別
     * @param date 基準日
     * @return ランキング種別文字列（rtype パラメータ用）
     */
    static String getRankingType2String(RankingType type, Date date) {
        SimpleDateFormat format = new SimpleDateFormat("yyyyMMdd");
        StringBuilder builder = new StringBuilder();
        switch (type) {
            case DAILY: {
                builder.append(format.format(date));
                builder.append(type.getId());
                break;
            }
            case WEEKLY: {
                builder.append(Utils.day2ThuesDay(date));
                builder.append(type.getId());
                break;
            }
            case MONTHLY: {
                builder.append(Utils.day2MonthOne(date));
                builder.append(type.getId());
                break;
            }
            case QUARTET: {
                builder.append(Utils.day2MonthOne(date));
                builder.append(type.getId());
                break;
            }
            default: {
                return "";
            }
        }
        System.out.println(builder.toString());
        return builder.toString();
    }
}
