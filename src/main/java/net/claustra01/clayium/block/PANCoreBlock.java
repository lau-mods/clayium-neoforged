package net.claustra01.clayium.block;

import net.claustra01.clayium.pan.IPANConductor;

/**
 * PAN Core block: conducts PAN cables and triggers an immediate network/cost refresh before opening its GUI.
 */
public class PANCoreBlock extends HorizontalClayContainerBlock implements IPANConductor {
    public PANCoreBlock(Properties properties) {
        super(properties, 11, "machinehull-10", "pancore", "pan", null);
    }
}
