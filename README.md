# 🎓 Online Course Enrollment System

> **📌 本仓库说明（软件测试课程 · 组合测试分组项目）**
>
> | 项 | 内容 |
> |---|---|
> | 原始开源项目 | https://github.com/ahmershahdev/course-enrollment-system （MIT License） |
> | 本仓库用途 | 在线选课系统组合测试、课程筛选专题与修复回归 |
> | 环境 | 推荐 JDK 17 或 21、Maven 3.8+。生成双报告另装 Ant 1.10 并加入 PATH |
> | 测试范围 | 使用 com.courseenrollment 包，避免引用旧版 src/main/java/model |
>
> [小组分支和提交流程](CONTRIBUTING.md) · [组合测试材料](combinatorial-testing/)

## 在 main 上运行

`main` 使用修复后的业务代码。默认运行全套测试，包含课程筛选扩展实验。请在仓库根目录执行，首次构建需要获取 Maven 依赖。

```sh
git clone https://github.com/LJL-11/course-enrollment-system-testing.git
cd course-enrollment-system-testing
mvn clean test
```

| 目的 | 命令 | 执行范围 |
| --- | --- | --- |
| 完整回归 | `mvn clean test` 或 `ant` | 385 项，包含新增的 6 条高阶用例和 14 条边界用例 |
| 独立核对课程管理 | `mvn clean test -Dtest=CourseManagementServiceTest` | 115 项，含 106 条筛选输入和 9 项其他断言 |
| 核对完整结果 | `python combinatorial-testing/scripts/run.py main` | 385 项全部通过，逐条对照[主分支执行明细](combinatorial-testing/results/main/junit.csv) |
| 复现课堂对照 | `python combinatorial-testing/scripts/run.py fixed` | 与原版相同的 365 项，另做 9 轮连续重启检查 |
| 验算课堂组合设计 | `python combinatorial-testing/scripts/audit.py` | 11 个模型，61 条样本，245 个可行取值对 |

Maven 报告在 `target/surefire-reports/` 和 `target/site/jacoco/index.html`。使用 Ant 可查看 `target/ant-reports/` 中的 JUnit 和 JaCoCo 双报告。每次构建会清理上次的 `target`，需要留档时先保存相应结果。启动选课程序可用 `mvn exec:java`，本机运行数据请勿提交。

## 课程筛选主案例（隋咏轩、周涛）

六因素筛选有 64 种有效输入，6 条两两样本覆盖全部 60 个可行取值对。加入 F04、F30、F51、F61 对应的 4 条高阶用例后，三元覆盖从 110/160（68.75%）提升至 150/160（93.75%），提高 25 个百分点。六因素两两样本和全组合各命中 23/28 个高级筛选分支，含 14 条边界用例的补充组 24 项全部通过，命中 28/28 个分支。见[完整设计与分组复现](combinatorial-testing/results/README.md)和[逐条实测](combinatorial-testing/results/course-filter-execution.csv)。

## 课堂原版与修复版对照

课堂报告固定使用同一批 365 项测试。原版通过 323 项、失败 42 项，修复版通过 365 项。新增的 20 项随默认回归执行，单独列在筛选专题中。原版业务基线见 [0e98747](https://github.com/LJL-11/course-enrollment-system-testing/tree/0e98747bf543965d30457f0d605f535f740e51a4)。当时的两份完整快照保留在 [test/seminar-integration](https://github.com/LJL-11/course-enrollment-system-testing/tree/test/seminar-integration) 和 [fix/seminar-regression](https://github.com/LJL-11/course-enrollment-system-testing/tree/fix/seminar-regression)。

- [课堂投影操作](seminar-demo/README.md#课堂投影) · 在组合实验或记录详情按 `P` 放大，按 `T` 切换暖白与黑金。
- [从 main 组装离线演示与现场重跑](seminar-demo/README.md) · [测试计划与复现](docs/研讨验收.md)
- [需求与约束](docs/需求判定.md) · [分工与数据口径](docs/模块与数据口径.md) · [组合输入与覆盖见证](combinatorial-testing/README.md)

## 原项目说明

<div align="center">

![Java](https://img.shields.io/badge/Java-17-orange?style=for-the-badge&logo=java) 
![Maven](https://img.shields.io/badge/Maven-3.8+-blue?style=for-the-badge&logo=apache-maven)
[![License](https://img.shields.io/badge/License-MIT-green.svg?style=for-the-badge)](LICENSE)
![Version](https://img.shields.io/badge/Version-1.0-purple?style=for-the-badge)

A robust and user-friendly course enrollment system built with Java, featuring student management, course administration, and comprehensive reporting.

<p align="center">
  <img src="docs/images/system-demo.gif" alt="System Demo" width="600">
</p>

[Features](#features) •
[Installation](#installation) •
[Usage](#usage) •
[Documentation](#documentation) •
[Contributing](#contributing) •
[License](#license)

</div>

## ✨ Features

### 🔐 User Authentication
- Secure login system
- Role-based access control (Student/Admin)
- Password encryption
- Session management

### 📚 Course Management
- Course creation and modification
- Enrollment limits
- Schedule management
- Prerequisites handling
- Course statistics

### 👨‍🎓 Student Portal
- Course enrollment/withdrawal
- Schedule viewing
- Grade tracking
- Progress reports
- Study schedule planning

### 📊 Reporting System
- Enrollment statistics
- Course popularity reports
- Student progress tracking
- Department-wise analytics
- Custom report generation

### 💾 Data Persistence
- Reliable data storage
- Automatic backups
- Data export capabilities
- CSV report generation

## 🚀 Installation

### Prerequisites
- Java JDK 17 or higher
- Maven 3.8+
- 2GB RAM minimum
- 500MB free disk space

### Quick Start
```bash
# Clone the repository
git clone https://github.com/ahmershahdev/course-enrollment-system.git

# Navigate to project directory
cd course-enrollment-system

# Build the project
mvn clean install

# Run the application
mvn exec:java
```

## 🎯 Usage

### Student Access
1. Launch the application
2. Choose "Register" for new users or "Login" for existing users
3. Enter your credentials
4. Access the student portal features:
   - View available courses
   - Enroll in courses
   - Check your schedule
   - Track your progress

### Admin Access
1. Login with admin credentials
2. Access administrative features:
   - Manage courses
   - View system statistics
   - Generate reports
   - Handle student enrollments

## 📖 Documentation

### System Architecture
The system follows a layered architecture:
- **Model Layer**: Contains all entity classes
- **Service Layer**: Business logic implementation
- **Data Layer**: Handles data persistence
- **UI Layer**: Command-line interface

### Key Components
```
src/
├── main/
│   └── java/
│       └── com/
│           └── courseenrollment/
│               ├── model/
│               │   ├── Student.java
│               │   ├── Course.java
│               │   └── ...
│               └── service/
│                   ├── AuthenticationService.java
│                   ├── CourseManagementService.java
│                   └── ...
```

### Data Flow
1. User Authentication
2. Service Layer Processing
3. Data Persistence
4. Response Generation

## 🤝 Contributing

We welcome contributions! Please follow these steps:

1. Fork the repository
2. Create a feature branch
3. Commit your changes
4. Push to your branch
5. Create a Pull Request

Please read our [Contributing Guidelines](CONTRIBUTING.md) for details.

## 📝 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## 🌟 Acknowledgments

- Thanks to all contributors
- Special thanks to the Java community
- Built with ❤️ by Syed Ahmer Shah

## 📧 Contact

Syed Ahmer Shah - [@ahmershahdev](https://github.com/ahmershahdev)

Project Link: [https://github.com/ahmershahdev/course-enrollment-system](https://github.com/ahmershahdev/course-enrollment-system)

---

<div align="center">
Made with ❤️ by <a href="https://github.com/ahmershahdev">Syed Ahmer Shah</a>

</div>
