package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;

public class AutoWalk extends Module {

    public AutoWalk() {
        super(AddonTemplate.CATEGORY, "auto-walk", "Автоматически зажимает клавишу движения вперед.");
    }

   @Override
    public void onDeactivate() {
    if (mc.options != null) {
    mc.options.keyUp.setDown(false);
    }
   }  
    @EventHandler
    private void onTick(TickEvent.Post event) {
    if (mc.player != null) {
   //mc.options.forwardKey.setPressed(true);
   mc.options.keyUp.setDown(true);
  }
 } 
}   
