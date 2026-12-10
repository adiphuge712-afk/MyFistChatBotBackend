package MyFirstSpringAiModel.MyFirstSpringAiModel.extract;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import org.springframework.stereotype.Component;

@Component
public class PlainTextExtractor implements TextExtractor {

	private static final Set<String> EXTENSIONS = Set.of("txt", "md", "csv", "json", "xml", "yml", "yaml", "log",
			"sql", "html", "css", "js", "jsx", "ts", "py", "java", "c", "cpp", "go", "rs", "sh", "properties");

	@Override
	public boolean supports(String extension) {
		return EXTENSIONS.contains(extension);
	}

	@Override
	public String extract(byte[] data) {
		String text = new String(data, StandardCharsets.UTF_8);
		if (text.indexOf('\0') >= 0) {
			throw new IllegalArgumentException("File does not look like text");
		}
		return text;
	}
}
