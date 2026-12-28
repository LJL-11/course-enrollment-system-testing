# 现场重跑的依赖

Java 运行环境由使用者提供。原项目的许可见同目录 LICENSE。演示端通过独立的 JUnit Platform 进程执行测试。下列未改动的库以独立 JAR 提供，归各自作者所有。JAR 内保留了原有的许可、NOTICE 和第三方说明。

- [JUnit Jupiter 5.9.2 与 JUnit Platform 1.9.2](https://github.com/junit-team/junit5/tree/r5.9.2) 采用 EPL 2.0，许可见 JAR 内的 META-INF/LICENSE.md。JUnit Params 的附加许可亦保留在 JAR 中。
- [OpenTest4J 1.2.0](https://github.com/ota4j-team/opentest4j/tree/r1.2.0)、[API Guardian 1.1.2](https://github.com/apiguardian-team/apiguardian/tree/r1.1.2) 和 [Apache Commons CSV 1.10.0](https://commons.apache.org/proper/commons-csv/) 使用 Apache License 2.0。同目录附 Apache-2.0.txt。
- [SLF4J API 2.0.7](https://www.slf4j.org/) 使用 MIT 许可，见 JAR 内的 META-INF/LICENSE.txt。课堂进程仅使用日志接口，正式 Maven 构建沿用项目中的日志实现。
