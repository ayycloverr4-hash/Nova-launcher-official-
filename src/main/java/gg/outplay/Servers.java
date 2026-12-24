package gg.outplay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;

import java.util.ArrayList;
import java.util.List;

/** Keeps the two built-in servers at the top of the multiplayer list, Outplay first. */
final class Servers {
    private static final String[][] BUILT_IN = {
            {"Outplay SMP", "outplaysmp.playsmp.xyz"},
            {"Clover SMP", "cloversmp.playsmp.xyz"}
    };

    static void ensure(Minecraft mc) {
        ServerList list = new ServerList(mc);
        list.load();
        List<ServerData> saved = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) saved.add(list.get(i));

        List<ServerData> ordered = new ArrayList<>();
        for (String[] server : BUILT_IN) {
            ordered.add(saved.stream().filter(s -> s.ip.equalsIgnoreCase(server[1])).findFirst()
                    .orElseGet(() -> new ServerData(server[0], server[1], ServerData.Type.OTHER)));
        }
        for (ServerData data : saved) {
            boolean builtIn = false;
            for (String[] server : BUILT_IN) builtIn |= data.ip.equalsIgnoreCase(server[1]);
            if (!builtIn) ordered.add(data);
        }
        saved.forEach(list::remove);
        ordered.forEach(data -> list.add(data, false));
        list.save();
    }
}
