import java.io.*;
import java.nio.charset.StandardCharsets;
import org.languagetool.JLanguageTool;
import org.languagetool.Languages;
import org.languagetool.rules.RuleMatch;

// Spike #466: LanguageTool's British English rules on each stdin line; one line out per line in: start,end,category,rule,first suggestion.
public class LT {
    public static void main(String[] args) throws Exception {
        JLanguageTool lt = new JLanguageTool(Languages.getLanguageForShortCode("en-GB"));
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));
        for (String line; (line = in.readLine()) != null; ) {
            StringBuilder b = new StringBuilder();
            for (RuleMatch m : lt.check(line)) {
                String fix = m.getSuggestedReplacements().isEmpty() ? "" : m.getSuggestedReplacements().get(0);
                b.append(m.getFromPos()).append('\t').append(m.getToPos()).append('\t').append(m.getRule().getCategory().getId())
                 .append('\t').append(m.getRule().getId()).append('\t').append(fix.replace('\t', ' ').replace('|', ' ')).append('|');
            }
            out.println(b);
        }
        out.flush();
    }
}
