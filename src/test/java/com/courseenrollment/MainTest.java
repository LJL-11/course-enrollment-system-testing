package com.courseenrollment;

import org.junit.jupiter.api.*;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Main 单元测试（1 号 付嘉一）
 *
 * 说明：Main 的目标方法均为 private static，无法直接调用。
 * 本测试类通过反射访问私有方法，不修改被测源码，避免影响其他组员。
 * 覆盖：isValidPassword 的 6 条 BPC 路径、isValidEmail、isValidStudentId、
 *       isSessionValid、generateStudentId，以及 null 输入缺陷验证。
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MainTest {

    // ---------- 反射工具 ----------

    private static Method privateMethod(String name, Class<?>... paramTypes) throws Exception {
        Method m = Main.class.getDeclaredMethod(name, paramTypes);
        m.setAccessible(true);
        return m;
    }

    private static Object invoke(Method m, Object... args) throws Exception {
        try {
            return m.invoke(null, args);
        } catch (InvocationTargetException e) {
            throw (Exception) e.getCause();
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Long> activityMap() throws Exception {
        Field f = Main.class.getDeclaredField("userLastActivity");
        f.setAccessible(true);
        return (Map<String, Long>) f.get(null);
    }

    // ---------- isValidPassword：6 条 BPC 路径 ----------

    @Test
    @Order(1)
    @DisplayName("P1 长度7位 -> false")
    void passwordP1TooShort() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertFalse((boolean) invoke(m, "Abc1!xy"), "7 位密码应被拒绝");
    }

    @Test
    @Order(2)
    @DisplayName("P2 缺大写 -> false")
    void passwordP2NoUppercase() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertFalse((boolean) invoke(m, "abc123!x"), "缺大写应被拒绝");
    }

    @Test
    @Order(3)
    @DisplayName("P3 缺小写 -> false")
    void passwordP3NoLowercase() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertFalse((boolean) invoke(m, "ABC123!X"), "缺小写应被拒绝");
    }

    @Test
    @Order(4)
    @DisplayName("P4 缺数字 -> false")
    void passwordP4NoDigit() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertFalse((boolean) invoke(m, "Abcdefg!"), "缺数字应被拒绝");
    }

    @Test
    @Order(5)
    @DisplayName("P5 缺特殊字符 -> false")
    void passwordP5NoSpecial() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertFalse((boolean) invoke(m, "Abcdefg1"), "缺特殊字符应被拒绝");
    }

    @Test
    @Order(6)
    @DisplayName("P6 全合法 -> true")
    void passwordP6Valid() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertTrue((boolean) invoke(m, "Abcdef1!"), "合法密码应通过");
    }

    @Test
    @Order(7)
    @DisplayName("边界：恰好8位全合法 -> true")
    void passwordBoundaryEight() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertTrue((boolean) invoke(m, "Aa1!!!!!"), "8 位且四类齐全应通过");
    }

    @Test
    @Order(8)
    @DisplayName("缺陷：null 输入抛 NPE（探索性测试发现）")
    void passwordNullThrowsNPE() throws Exception {
        Method m = privateMethod("isValidPassword", String.class);
        assertThrows(NullPointerException.class, () -> invoke(m, new Object[]{null}),
                "Main.java:64 password.length() 未判空，预期抛 NPE");
    }

    // ---------- isValidEmail ----------

    @Test
    @Order(9)
    @DisplayName("邮箱：合法格式 -> true")
    void emailValid() throws Exception {
        Method m = privateMethod("isValidEmail", String.class);
        assertTrue((boolean) invoke(m, "tom@example.com"));
    }

    @Test
    @Order(10)
    @DisplayName("邮箱：缺域名后缀 -> false")
    void emailMissingSuffix() throws Exception {
        Method m = privateMethod("isValidEmail", String.class);
        assertFalse((boolean) invoke(m, "abc@"));
    }

    @Test
    @Order(11)
    @DisplayName("邮箱：null 与空串 -> false")
    void emailNullAndEmpty() throws Exception {
        Method m = privateMethod("isValidEmail", String.class);
        assertFalse((boolean) invoke(m, new Object[]{null}));
        assertFalse((boolean) invoke(m, ""));
        assertFalse((boolean) invoke(m, "   "));
    }

    // ---------- isValidStudentId ----------

    @Test
    @Order(12)
    @DisplayName("学号：合法 S+6位 -> true")
    void studentIdValid() throws Exception {
        Method m = privateMethod("isValidStudentId", String.class);
        assertTrue((boolean) invoke(m, "S123456"));
    }

    @Test
    @Order(13)
    @DisplayName("学号：位数不足/无前缀/null -> false")
    void studentIdInvalid() throws Exception {
        Method m = privateMethod("isValidStudentId", String.class);
        assertFalse((boolean) invoke(m, "S12345"));
        assertFalse((boolean) invoke(m, "123456"));
        assertFalse((boolean) invoke(m, new Object[]{null}));
    }

    // ---------- isSessionValid / updateUserActivity ----------

    @Test
    @Order(14)
    @DisplayName("会话：无记录 -> false；刚更新 -> true")
    void sessionValidity() throws Exception {
        Method isValid = privateMethod("isSessionValid", String.class);
        Method update = privateMethod("updateUserActivity", String.class);
        String user = "testSessionUser";

        activityMap().remove(user);
        assertFalse((boolean) invoke(isValid, user), "无活动记录应视为无效");

        invoke(update, user);
        assertTrue((boolean) invoke(isValid, user), "刚更新活动记录应视为有效");

        activityMap().remove(user);
    }

    @Test
    @Order(15)
    @DisplayName("会话：31分钟前活动 -> 过期 false")
    void sessionExpired() throws Exception {
        Method isValid = privateMethod("isSessionValid", String.class);
        String user = "expiredUser";
        activityMap().put(user, System.currentTimeMillis() - 31L * 60 * 1000);
        assertFalse((boolean) invoke(isValid, user), "超过 30 分钟应过期");
        activityMap().remove(user);
    }

    // ---------- generateStudentId ----------

    @Test
    @Order(16)
    @DisplayName("生成的学号符合 S+6位 格式")
    void generatedStudentIdFormat() throws Exception {
        // 只注入 authService 依赖，避免调用 initializeServices 触发数据加载日志
        Field authField = Main.class.getDeclaredField("authService");
        authField.setAccessible(true);
        authField.set(null, new com.courseenrollment.service.AuthenticationService());

        Method gen = privateMethod("generateStudentId");
        String id = (String) invoke(gen);
        assertTrue(id.matches("^S\\d{6}$"), "生成学号应匹配 S+6位数字：" + id);
    }
}
