import java.io.*;
import java.nio.charset.StandardCharsets;
import opennlp.tools.postag.*;

// Spike #466: tags whitespace-tokenised lines from stdin, one line of tags out per line in.
public class Tag {
    public static void main(String[] args) throws Exception {
        POSTaggerME tagger = new POSTaggerME(new POSModel(new File(args[0])));
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8));
        for (String line; (line = in.readLine()) != null; ) {
            if (line.isBlank()) { out.println(); continue; }
            String[] words = line.trim().split(" ");
            String[] tags = tagger.tag(words);
            if (args.length > 1) {
                double[] p = tagger.probs();
                for (int i = 0; i < tags.length; i++) tags[i] = tags[i] + "/" + String.format("%.4f", p[i]);
            }
            out.println(String.join(" ", tags));
        }
        out.flush();
    }
}
