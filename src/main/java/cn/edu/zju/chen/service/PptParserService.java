package cn.edu.zju.chen.service;

import cn.edu.zju.chen.model.Slide;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xslf.usermodel.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

@Slf4j
@Service
public class PptParserService {

    private final Path uploadDir;

    public PptParserService(@Value("${UPLOAD_DIR:./uploads}") String uploadDir) {
        this.uploadDir = Path.of(uploadDir);
    }

    /** 保存上传文件，返回文件路径 */
    public Path saveFile(MultipartFile file) throws IOException {
        Files.createDirectories(uploadDir);
        String filename = System.currentTimeMillis() + "_" + file.getOriginalFilename();
        Path filePath = uploadDir.resolve(filename);
        Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
        log.info("文件已保存: {}", filePath);
        return filePath;
    }

    /** 解析 PPTX 提取文本 */
    public List<Slide> parse(MultipartFile file) throws IOException {
        List<Slide> slides = new ArrayList<>();

        try (InputStream is = file.getInputStream();
             XMLSlideShow ppt = new XMLSlideShow(is)) {

            for (int i = 0; i < ppt.getSlides().size(); i++) {
                XSLFSlide xslfSlide = ppt.getSlides().get(i);
                Slide slide = new Slide();
                slide.setIndex(i);

                String title = "";
                StringBuilder content = new StringBuilder();

                for (XSLFShape shape : xslfSlide.getShapes()) {
                    if (shape instanceof XSLFTextShape textShape) {
                        String text = textShape.getText();
                        if (text == null || text.isBlank()) continue;
                        text = text.trim();
                        if (title.isEmpty()) {
                            title = text;
                        } else {
                            if (!content.isEmpty()) content.append("\n");
                            content.append(text);
                        }
                    }
                }

                slide.setTitle(title);
                slide.setContent(content.toString());

                // 提取备注
                try {
                    var notes = xslfSlide.getNotes();
                    if (notes != null) {
                        StringBuilder notesText = new StringBuilder();
                        for (XSLFShape shape : notes.getShapes()) {
                            if (shape instanceof XSLFTextShape textShape) {
                                String text = textShape.getText();
                                if (text != null && !text.isBlank()) {
                                    if (!notesText.isEmpty()) notesText.append("\n");
                                    notesText.append(text.trim());
                                }
                            }
                        }
                        slide.setNotes(notesText.toString());
                    } else {
                        slide.setNotes("");
                    }
                } catch (Exception e) {
                    slide.setNotes("");
                }

                slides.add(slide);
            }
        }

        log.info("解析完成，共 {} 页幻灯片", slides.size());
        return slides;
    }

    /** 渲染指定幻灯片为 base64 PNG */
    public String renderSlide(String filePath, int slideIndex) throws IOException {
        try (InputStream is = Files.newInputStream(Path.of(filePath));
             XMLSlideShow ppt = new XMLSlideShow(is)) {

            List<XSLFSlide> slides = ppt.getSlides();
            if (slideIndex >= slides.size()) {
                throw new IllegalArgumentException("幻灯片索引超出范围: " + slideIndex);
            }

            Dimension pageSize = ppt.getPageSize();
            BufferedImage image = new BufferedImage(pageSize.width, pageSize.height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setPaint(Color.WHITE);
            graphics.fillRect(0, 0, pageSize.width, pageSize.height);

            slides.get(slideIndex).draw(graphics);
            graphics.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        }
    }
}
