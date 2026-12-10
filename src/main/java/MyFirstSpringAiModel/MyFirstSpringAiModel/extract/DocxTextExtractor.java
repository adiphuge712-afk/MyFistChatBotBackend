package MyFirstSpringAiModel.MyFirstSpringAiModel.extract;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import org.springframework.stereotype.Component;

/** Reads paragraph text straight from word/document.xml, with XXE disabled and a cap on inflated size. */
@Component
public class DocxTextExtractor implements TextExtractor {

	private static final String DOCUMENT_ENTRY = "word/document.xml";
	private static final long MAX_INFLATED_BYTES = 20L * 1024 * 1024;

	@Override
	public boolean supports(String extension) {
		return "docx".equals(extension);
	}

	@Override
	public String extract(byte[] data) throws IOException {
		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(data))) {
			for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
				if (DOCUMENT_ENTRY.equals(entry.getName())) {
					return readParagraphs(new BoundedInputStream(zip, MAX_INFLATED_BYTES));
				}
			}
		}
		throw new IllegalArgumentException("Not a valid .docx file");
	}

	private static String readParagraphs(InputStream in) throws IOException {
		XMLInputFactory factory = XMLInputFactory.newFactory();
		factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
		factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
		StringBuilder text = new StringBuilder();
		try {
			XMLStreamReader xml = factory.createXMLStreamReader(in);
			boolean inText = false;
			while (xml.hasNext()) {
				int event = xml.next();
				if (event == XMLStreamConstants.START_ELEMENT) {
					String name = xml.getLocalName();
					inText = "t".equals(name);
					if ("tab".equals(name)) {
						text.append('\t');
					} else if ("br".equals(name)) {
						text.append('\n');
					}
				} else if (event == XMLStreamConstants.CHARACTERS && inText) {
					text.append(xml.getText());
				} else if (event == XMLStreamConstants.END_ELEMENT) {
					inText = false;
					if ("p".equals(xml.getLocalName())) {
						text.append('\n');
					}
				}
			}
		} catch (XMLStreamException e) {
			throw new IllegalArgumentException("Could not read the .docx file", e);
		}
		return text.toString();
	}

	private static final class BoundedInputStream extends InputStream {
		private final InputStream in;
		private long remaining;

		BoundedInputStream(InputStream in, long limit) {
			this.in = in;
			this.remaining = limit;
		}

		@Override
		public int read() throws IOException {
			if (remaining-- <= 0) {
				throw new IOException("Document is too large once decompressed");
			}
			return in.read();
		}

		@Override
		public int read(byte[] b, int off, int len) throws IOException {
			if (remaining <= 0) {
				throw new IOException("Document is too large once decompressed");
			}
			int n = in.read(b, off, (int) Math.min(len, remaining));
			if (n > 0) {
				remaining -= n;
			}
			return n;
		}
	}
}
