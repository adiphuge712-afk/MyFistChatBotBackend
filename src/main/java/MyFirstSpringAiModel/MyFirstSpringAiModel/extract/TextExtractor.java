package MyFirstSpringAiModel.MyFirstSpringAiModel.extract;

import java.io.IOException;

/** Turns the bytes of one kind of uploaded file into plain text. New file types = new implementation. */
public interface TextExtractor {

	boolean supports(String extension);

	String extract(byte[] data) throws IOException;
}
