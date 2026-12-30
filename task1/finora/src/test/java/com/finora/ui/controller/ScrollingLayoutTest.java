package com.finora.ui.controller;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression guard for the "screens do not scroll" bug: the shell and
 * login ScrollPanes used fitToHeight="true", which squeezed every page
 * into the viewport height so panels clipped and no scrollbar appeared.
 * These checks run without a database or JavaFX toolkit.
 */
class ScrollingLayoutTest {

    private static final List<String> PAGES = List.of(
            "dashboard", "accounts", "transactions", "payments", "pay-transfer",
            "scheduled", "products", "cards", "goals", "loans", "ledger",
            "reports", "monthly", "alerts", "settings");

    private Document fxml(String name) throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/fxml/" + name + ".fxml")) {
            assertNotNull(in, name + ".fxml missing from classpath");
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().parse(in);
        }
    }

    private Element byFxId(Document doc, String fxId) {
        NodeList all = doc.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Element element = (Element) all.item(i);
            if (fxId.equals(element.getAttributeNS(
                    "http://javafx.com/fxml/1", "id"))) {
                return element;
            }
        }
        return null;
    }

    @Test void shellContentScrollsVertically() throws Exception {
        Element content = byFxId(fxml("shell"), "contentScroll");
        assertNotNull(content, "contentScroll missing");
        assertEquals("true", content.getAttribute("fitToWidth"));
        assertEquals("false", content.getAttribute("fitToHeight"),
                "fitToHeight squeezes pages into the viewport and kills scrolling");
        assertEquals("ALWAYS", content.getAttribute("vbarPolicy"));
        Element nav = byFxId(fxml("shell"), "navScroll");
        assertNotNull(nav, "navScroll missing");
        assertNotEquals("true", nav.getAttribute("fitToHeight"));
        assertEquals("NEVER", nav.getAttribute("hbarPolicy"));
    }

    @Test void loginScrollsVertically() throws Exception {
        Element root = fxml("login").getDocumentElement();
        assertEquals("ScrollPane", root.getTagName());
        assertEquals("true", root.getAttribute("fitToWidth"));
        assertEquals("false", root.getAttribute("fitToHeight"),
                "login card must scroll at small window heights, not squeeze");
        assertEquals("NEVER", root.getAttribute("hbarPolicy"));
    }

    @Test void pageRootsDoNotClampHeight() throws Exception {
        for (String page : PAGES) {
            Element root = fxml(page).getDocumentElement();
            assertEquals("", root.getAttribute("prefHeight"),
                    page + " root prefHeight would clamp the page height");
            assertEquals("", root.getAttribute("maxHeight"),
                    page + " root maxHeight would clamp the page height");
        }
    }

    @Test void wheelForwardingDecisions() {
        // Inner table at its bottom: wheel-down must reach the page.
        assertFalse(ShellController.scrollBarCanScroll(1, 0, 1, -40));
        // Inner table mid-scroll: wheel-down stays with the table.
        assertTrue(ShellController.scrollBarCanScroll(0.5, 0, 1, -40));
        // Inner table at its top: wheel-up must reach the page.
        assertFalse(ShellController.scrollBarCanScroll(0, 0, 1, 40));
        assertTrue(ShellController.scrollBarCanScroll(0.5, 0, 1, 40));
        // Nothing to scroll inside (few rows): always forward.
        assertFalse(ShellController.scrollBarCanScroll(0, 0, 0, -40));
        assertEquals(0, ShellController.clamp01(-0.2));
        assertEquals(1, ShellController.clamp01(1.2));
        assertEquals(0.5, ShellController.clamp01(0.5));
    }
}
