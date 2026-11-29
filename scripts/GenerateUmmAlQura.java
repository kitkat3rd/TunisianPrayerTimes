import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.chrono.HijrahChronology;
import java.time.temporal.ChronoField;

/** From the repository root, run: java scripts/GenerateUmmAlQura.java */
public class GenerateUmmAlQura {
    public static void main(String[] args) throws Exception {
        var years = HijrahChronology.INSTANCE.range(ChronoField.YEAR);
        var table = new StringBuilder("year\tstart");
        for (int month = 1; month <= 12; month++) table.append('\t').append(month);
        table.append('\n');
        for (int year = (int) years.getMinimum(); year <= years.getMaximum(); year++) {
            table.append(year).append('\t').append(LocalDate.from(HijrahDate.of(year, 1, 1)));
            for (int month = 1; month <= 12; month++) {
                table.append('\t').append(HijrahDate.of(year, month, 1).lengthOfMonth());
            }
            table.append('\n');
        }
        var output = Path.of(args.length == 0 ? "scripts/data/umm-al-qura.tsv" : args[0]);
        Files.createDirectories(output.toAbsolutePath().getParent());
        Files.writeString(output, table);
    }
}
