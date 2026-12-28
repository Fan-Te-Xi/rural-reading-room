package cn.shuxiang.room.common;

import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** 按行构造供表格软件打开的 UTF-8 文件。借阅报表和活动签到表共用同一套转义规则。 */
public final class Csv {
    /** 暂存待导出的 CSV 内容，开头的编码标记帮助表格软件识别中文。 */
    private final StringBuilder buffer = new StringBuilder("\uFEFF");

    public Csv(String... headers) {
        add((Object[]) headers);
    }

    /** 逐格处理引号、分隔符和可能被表格软件识别为公式的首字符。 */
    public void add(Object... columns) {
        for (int i = 0; i < columns.length; i++) {
            String s = Objects.toString(columns[i], "");
            if (!s.isBlank() && "=+-@".indexOf(s.stripLeading().charAt(0)) >= 0) s = "'" + s;
            if (i > 0) buffer.append(',');
            buffer.append('"').append(s.replace("\"", "\"\"")).append('"');
        }
        buffer.append("\r\n");
    }

    /** 设置 CSV 响应头和下载文件名，将内存中生成的数据作为附件返回。 */
    public ResponseEntity<byte[]> send(String name) {
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"" + name + ".csv\"")
                .header("Content-Type", "text/csv; charset=utf-8")
                .body(buffer.toString().getBytes(StandardCharsets.UTF_8));
    }
}
