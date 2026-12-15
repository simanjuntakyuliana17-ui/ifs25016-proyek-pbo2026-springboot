package org.delcom.ifs25016springbootjournal;

import com.vaadin.flow.server.AppShellSettings;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AppShellConfigTest {

    @Test
    void configurePageMemasangFontDanFavicon() {
        AppShellSettings settings = mock(AppShellSettings.class);

        new App().configurePage(settings);

        verify(settings).addLink(startsWith("https://fonts.googleapis.com/"), anyMap());
        verify(settings).addFavIcon(eq("icon"), startsWith("data:image/svg+xml"), eq("any"));
    }
}
