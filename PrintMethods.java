import java.lang.reflect.Method;
public class PrintMethods {
    public static void main(String[] args) throws Exception {
        Class<?> clazz = Class.forName("com.mojang.renderpearl.api.commands.CommandEncoder");
        for (Method m : clazz.getMethods()) {
            System.out.println(m);
        }
    }
}
