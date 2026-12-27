package cn.shuxiang.room.dto.loan;

import jakarta.validation.constraints.*;

import java.util.*;

/** renewed 是页面上看到的已续借次数。两次提交同一旧值时，只有第一次可以成功。 */
public record RenewRequest(@NotNull @Min(0) Integer renewed) {}
