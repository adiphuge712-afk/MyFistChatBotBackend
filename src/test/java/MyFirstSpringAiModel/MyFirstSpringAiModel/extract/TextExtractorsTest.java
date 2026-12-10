package MyFirstSpringAiModel.MyFirstSpringAiModel.extract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

class TextExtractorsTest {

	@Test
	void extractsTextFromPdf() throws Exception {
		byte[] pdf;
		try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			PDPage page = new PDPage();
			doc.addPage(page);
			try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
				cs.beginText();
				cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
				cs.newLineAtOffset(50, 700);
				cs.showText("Quarterly revenue grew");
				cs.endText();
			}
			doc.save(out);
			pdf = out.toByteArray();
		}
		PdfTextExtractor extractor = new PdfTextExtractor();
		assertTrue(extractor.supports("pdf"));
		assertTrue(extractor.extract(pdf).contains("Quarterly revenue grew"));
	}

	@Test
	void pdfExtractorRejectsGarbage() {
		assertThrows(Exception.class, () -> new PdfTextExtractor().extract("not a pdf".getBytes()));
	}

	@Test
	void extractsParagraphsFromDocx() throws Exception {
		String xml = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>"
				+ "<w:p><w:r><w:t>First paragraph</w:t></w:r></w:p>"
				+ "<w:p><w:r><w:t>Second </w:t></w:r><w:r><w:t>paragraph</w:t></w:r></w:p></w:body></w:document>";
		byte[] docx = zip("word/document.xml", xml);

		String text = new DocxTextExtractor().extract(docx);

		assertEquals("First paragraph\nSecond paragraph\n", text);
	}

	@Test
	void docxWithoutDocumentXmlIsRejected() throws Exception {
		assertThrows(IllegalArgumentException.class, () -> new DocxTextExtractor().extract(zip("other.txt", "x")));
	}

	@Test
	void docxExternalEntitiesAreNotExpanded() throws Exception {
		String xml = "<?xml version=\"1.0\"?><!DOCTYPE d [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"
				+ "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
				+ "<w:p><w:r><w:t>&x;</w:t></w:r></w:p></w:document>";
		String text;
		try {
			text = new DocxTextExtractor().extract(zip("word/document.xml", xml));
		} catch (IllegalArgumentException rejected) {
			return; // refusing the document is also a safe outcome
		}
		assertFalse(text.contains("root:"));
	}

	@Test
	void plainTextRejectsBinary() {
		assertThrows(IllegalArgumentException.class, () -> new PlainTextExtractor().extract(new byte[] { 'a', 0 }));
		assertTrue(new PlainTextExtractor().supports("md"));
		assertFalse(new PlainTextExtractor().supports("exe"));
	}

	private static byte[] zip(String entry, String content) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(out)) {
			zip.putNextEntry(new ZipEntry(entry));
			zip.write(content.getBytes());
			zip.closeEntry();
		}
		return out.toByteArray();
	}
}
