// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.rifisfun.typedtext;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import app.edbfi.behaviour.xml.nodes.DomNode;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class TypedTextTest {
    private static final String LAYOUT = "<FrameLayout xmlns:android='a' android:background='@drawable/box'>"
            + "<ScrollView android:padding='@dimen/space'><EditText android:padding='1dp'/></ScrollView></FrameLayout>";

    @Test
    public void turnsTheScrollViewsPaddingIntoAMargin() throws Exception {
        Map<String, DomNode> layouts = new LinkedHashMap<>();
        for (String name : TypedText.LAYOUTS) layouts.put(name, DomNode.parse(LAYOUT));
        Runnable edit = TypedText.edit(layouts);
        for (DomNode layout : layouts.values()) assertEquals(DomNode.parse(LAYOUT).toString(), layout.toString());
        edit.run();
        String margin = LAYOUT.replace("ScrollView android:padding", "ScrollView android:layout_margin");
        for (DomNode layout : layouts.values()) assertEquals(DomNode.parse(margin).toString(), layout.toString());
    }

    @Test
    public void refusesAnotherLayoutBeforeChangingAny() throws Exception {
        String scroll = "<ScrollView android:padding='@dimen/space'>";
        for (String changed : new String[] {
            LAYOUT.replace("ScrollView", "ListView"),
            LAYOUT.replace("</FrameLayout>", "<ScrollView android:padding='1dp'/></FrameLayout>"),
            LAYOUT.replace(scroll, "<ScrollView>"),
            LAYOUT.replace(scroll, "<ScrollView android:padding='1dp' android:layout_margin='1dp'>"),
            LAYOUT.replace(scroll, "<ScrollView android:padding='1dp' android:layout_marginStart='1dp'>"),
            LAYOUT.replace(scroll, "<ScrollView android:padding='1dp' android:background='#fff'>"),
            LAYOUT.replace("FrameLayout", "ViewGroup"),
            "<ScrollView xmlns:android='a' android:padding='1dp'/>",
        }) {
            Map<String, DomNode> layouts = new LinkedHashMap<>();
            layouts.put("good", DomNode.parse(LAYOUT));
            layouts.put("changed", DomNode.parse(changed));
            assertThrows(changed, IllegalStateException.class, () -> TypedText.edit(layouts));
            assertEquals(DomNode.parse(LAYOUT).toString(), layouts.get("good").toString());
        }
    }
}
