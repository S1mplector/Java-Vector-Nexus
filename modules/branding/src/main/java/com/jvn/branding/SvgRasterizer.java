package com.jvn.branding;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.apache.batik.transcoder.TranscoderException;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.ImageTranscoder;
import org.xml.sax.SAXException;

/**
 * Turns an SVG file into a picture with the Batik library.
 *
 * <p>It is meant for small artwork from projects, which may come from someone else. The size of the file and
 * the picture is therefore limited, scripts for loading aren't run, and nothing outside the file is read,
 * neither other files nor addresses on the internet. Menus use it for icons and {@link EngineBranding} for
 * logos.
 */
public final class SvgRasterizer {
  /** Largest file that is accepted, in bytes. */
  private static final int MAX_SVG_BYTES = 256 * 1024;

  private SvgRasterizer() {}

  /**
   * Draws an SVG image. Its external files aren't loaded.
   *
   * @param input SVG document of at most 256 KiB; it stays open
   * @param width width in pixels, 1 through 1024; the height is limited to the same number
   * @throws IOException if the document is invalid or a limit is exceeded
   */
  public static BufferedImage render(InputStream input, int width) throws IOException {
    byte[] bytes = input.readNBytes(MAX_SVG_BYTES + 1);
    if (bytes.length > MAX_SVG_BYTES) throw new IOException("SVG is too large");
    if (width < 1 || width > 1024) throw new IOException("SVG raster size is out of range");

    try {
      var factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      factory.setXIncludeAware(false);
      var document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
      var root = document.getDocumentElement();
      if (!"svg".equals(root.getLocalName()) || !"http://www.w3.org/2000/svg".equals(root.getNamespaceURI())) {
        throw new IOException("Expected an SVG document");
      }
      String[] viewBox = root.getAttribute("viewBox").trim().split("[,\\s]+");
      if (viewBox.length == 4 && !root.hasAttribute("width") && !root.hasAttribute("height")) {
        root.setAttribute("width", viewBox[2]);
        root.setAttribute("height", viewBox[3]);
      }

      var transcoder = new BufferedImageTranscoder();
      transcoder.addTranscodingHint(ImageTranscoder.KEY_WIDTH, (float) width);
      transcoder.addTranscodingHint(ImageTranscoder.KEY_MAX_WIDTH, (float) width);
      transcoder.addTranscodingHint(ImageTranscoder.KEY_MAX_HEIGHT, (float) width);
      transcoder.addTranscodingHint(ImageTranscoder.KEY_EXECUTE_ONLOAD, false);
      transcoder.addTranscodingHint(ImageTranscoder.KEY_ALLOW_EXTERNAL_RESOURCES, false);
      transcoder.transcode(new TranscoderInput(document), null);
      if (transcoder.image == null) throw new IOException("SVG produced no image");
      return transcoder.image;
    } catch (ParserConfigurationException | SAXException | TranscoderException ex) {
      throw new IOException("Cannot render SVG", ex);
    }
  }

  /** Receives the finished picture from Batik and keeps it, instead of writing it to a file. */
  private static final class BufferedImageTranscoder extends ImageTranscoder {
    private BufferedImage image;

    @Override public BufferedImage createImage(int width, int height) {
      return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    @Override public void writeImage(BufferedImage result, TranscoderOutput output) {
      image = result;
    }
  }
}
