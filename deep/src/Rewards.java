package twix.deep;

import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import java.nio.file.*;
import java.io.*;
import java.util.*;

final class Rewards {
    final DeepHorror plugin;
    final File file;
    final YamlConfiguration queue;
    Rewards(DeepHorror plugin){
        this.plugin=plugin;
        file=new File(plugin.getDataFolder(),"payments.yml");
        queue=YamlConfiguration.loadConfiguration(file);
    }
    void enqueue(UUID fight,UUID player,int rank){
        String key=fight+"_"+player+"_";
        if(rank==2||rank==3) add(key+"coins",plugin.getConfig().getInt("rewards.coins"));
        if(rank>=3&&rank<=5) add(key+"money",plugin.getConfig().getDouble("rewards.money."+rank));
    }
    private void add(String key,double amount){
        if(amount>0&&!queue.contains(key))queue.set(key+".amount",amount);
    }
    private boolean save(){
        try{
            Path dest=file.toPath(),tmp=dest.resolveSibling("payments.tmp");
            queue.save(tmp.toFile());
            Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            return true;
        }catch(IOException ex){plugin.getLogger().severe(ex.toString());return false;}
    }
    // Unknown outcome after process crash or provider exception must never be replayed automatically.
    void flush(){
        for(String key:queue.getKeys(false)){
            if(queue.getBoolean(key+".review"))continue;
            String[] ids=key.split("_");
            UUID who=UUID.fromString(ids[1]);
            boolean coins=ids[2].equals("coins");
            Plugin p=Bukkit.getPluginManager().getPlugin(coins?"PlayerPoints":"Vault");
            if(p==null||!p.isEnabled())continue;
            double amount=queue.getDouble(key+".amount");
            try{
                Object api;
                Class<?> type;
                if(coins){
                    api=p.getClass().getMethod("getAPI").invoke(p);
                    type=api.getClass();
                }else{
                    type=p.getClass().getClassLoader().loadClass("net.milkbowl.vault.economy.Economy");
                    api=Bukkit.getServicesManager().load(type);
                    if(api==null)continue;
                }
                queue.set(key+".review",true);
                if(!save()){queue.set(key+".review",null);return;}
                boolean ok;
                if(coins)ok=(boolean)type.getMethod("give",UUID.class,int.class).invoke(api,who,(int)amount);
                else{
                    Object result=type.getMethod("depositPlayer",OfflinePlayer.class,double.class)
                        .invoke(api,Bukkit.getOfflinePlayer(who),amount);
                    ok=(boolean)result.getClass().getMethod("transactionSuccess").invoke(result);
                }
                if(ok){
                    plugin.getLogger().info("Paid "+key+" "+amount);
                    queue.set(key,null);
                }else queue.set(key+".review",null);
                if(!save())return;
            }catch(Exception ex){plugin.getLogger().severe("Check payment "+key+": "+ex);}
        }
    }
    void commit(){
        if(save())flush();
        if(!queue.getKeys(false).isEmpty())plugin.getLogger().warning("Outstanding payments in payments.yml");
    }
}
