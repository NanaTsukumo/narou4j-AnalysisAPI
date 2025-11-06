package narou4j.entities;

/**
 * 小説の本文と目次情報を保持するエンティティクラス.
 * <p>
 * 小説の各話のタイトル、ページ番号、本文を保持します。
 * また、章見出し（チャプター）かどうかのフラグも持ちます。
 * </p>
 */
public class NovelBody {
    /** 小説コード */
    private String ncode;
    /** 話または章のタイトル */
    private String title;
    /** ページ番号 */
    private int page;
    /** 本文（HTML整形済み） */
    private String body;
    /** 章見出しかどうかのフラグ */
    private boolean isChapter = false;

    public String getNcode() {
        return ncode;
    }

    public void setNcode(String ncode) {
        this.ncode = ncode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public boolean isChapter() {
        return isChapter;
    }

    public void setChapter(boolean chapter) {
        isChapter = chapter;
    }

    @Override
    public String toString() {
        return "NovelBody{" + '\'' +
                "ncode='" + ncode + '\'' +
                ", title='" + title + '\'' +
                ", page=" + page +
                ", body='" + body + '\'' +
                ", isChapter=" + isChapter +
                '}';
    }
}
