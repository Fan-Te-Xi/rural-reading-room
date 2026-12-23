package cn.shuxiang.room;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.springframework.http.ResponseEntity;

final class Csv {
    private final StringBuilder buffer = new StringBuilder("\uFEFF");
    Csv(String... headers) { add((Object[]) headers); }

    void add(Object... columns) {
        for (int i=0; i<columns.length; i++) {
            String s = Objects.toString(columns[i],"");
            if (!s.isBlank() && "=+-@".indexOf(s.stripLeading().charAt(0)) >= 0) s = "'" + s;
            if (i > 0) buffer.append(',');
            buffer.append('"').append(s.replace("\"","\"\"")).append('"');
        }
        buffer.append("\r\n");
    }

    ResponseEntity<byte[]> send(String name) {
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=\"" + name + ".csv\"")
            .header("Content-Type","text/csv; charset=utf-8").body(buffer.toString().getBytes(StandardCharsets.UTF_8));
    }
}
