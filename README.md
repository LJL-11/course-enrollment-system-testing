# 🎓 Online Course Enrollment System

> **📌 本仓库说明（软件测试课程 · 组合测试分组项目）**
>
> | 项 | 内容 |
> |---|---|
> | 原始开源项目 | https://github.com/ahmershahdev/course-enrollment-system （MIT License） |
> | 本仓库用途 | 在线选课系统课堂研讨与组合测试的独立修复验证分支 |
> | 环境 | 推荐 JDK 17 或 21、Maven 3.8+。生成双报告另装 Ant 1.10 并加入 PATH |
> | 测试范围 | 使用 com.courseenrollment 包，避免引用旧版 src/main/java/model |
>
> [小组分支和提交流程](CONTRIBUTING.md) · [组合测试材料](combinatorial-testing/)

## 修复验证工程

当前目录包含独立修复后的业务代码。请在本目录执行以下命令。对照原始行为时请切换到单独的原版测试工程。

```sh
mvn clean test
python combinatorial-testing/scripts/run.py fixed
```

校验目标为原版与修复版测试、输入和断言一致，修复版 365 项通过，并通过 9 轮独立进程重启检查。请使用干净的实验目录，旧版损坏记录不在自动迁移范围内。原版保留了 GitHub 的业务基线。

## 研讨集成版

**原始业务代码**保留在本地 `test/seminar-integration`，基于 [GitHub 0e98747](https://github.com/LJL-11/course-enrollment-system-testing/tree/0e98747bf543965d30457f0d605f535f740e51a4)。另一份修复工程使用 `fix/seminar-regression`。二者运行相同的 365 项测试，原版 323 项通过、42 项失败，修复版全部通过。严格 Maven 和 Ant 命令会因原版失败返回非零。需要双报告并核对故障时，在原版工程运行下面的命令。

```sh
python combinatorial-testing/scripts/audit.py
python combinatorial-testing/scripts/run.py baseline
```

在修复工程使用 `python combinatorial-testing/scripts/run.py fixed`。复现脚本检查失败编号、断言、观测值和覆盖率会话。各项证据路径和条件见下列文档。

- [测试计划与复现](docs/研讨验收.md) · [需求与约束](docs/需求判定.md) · [分工与数据口径](docs/模块与数据口径.md)
- [组合输入、生成器与见证](combinatorial-testing/README.md) · [课堂查阅与现场重跑](seminar-demo/README.md)

## 原仓库快速开始

在仓库根目录运行以下命令。首次运行需联网下载依赖。

```sh
git clone https://github.com/LJL-11/course-enrollment-system-testing.git
cd course-enrollment-system-testing
mvn clean test
```

- JUnit 结果在 `target/surefire-reports/`，覆盖率见 `target/site/jacoco/index.html`。
- 运行 `ant` 会重新测试，并在 `target/ant-reports/` 下生成 `junit-html/index.html` 和 `jacoco-html/index.html`。
- 可选的 `ant mutation` 仅对 Main 运行 PIT 变异测试，结果见 `target/ant-reports/pit-html/`。
- 用 `mvn exec:java` 启动程序。运行后检查数据文件变化，勿把本机记录提交到仓库。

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
