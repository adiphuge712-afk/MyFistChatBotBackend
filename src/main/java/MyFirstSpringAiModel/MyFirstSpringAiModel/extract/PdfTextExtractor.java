package MyFirstSpringAiModel.MyFirstSpringAiModel.extract;

import java.io.IOException;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

@Component
public class PdfTextExtractor implements TextExtractor {

	private static final int MAX_PAGES = 200;

	@Override
	public boolean supports(String extension) {
		return "pdf".equals(extension);
	}

	@Override
	public String extract(byte[] data) throws IOException {
		try (PDDocument document = Loader.loadPDF(data)) {
			if (document.isEncrypted()) {
				throw new IllegalArgumentException("Password-protected PDFs are not supported");
			}
			PDFTextStripper stripper = new PDFTextStripper();
			stripper.setEndPage(MAX_PAGES);
			return stripper.getText(document);
		}
	}
}
