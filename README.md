# 🎓 Online Course Enrollment System

> **📌 本仓库说明（软件测试课程 · 组合测试分组项目）**
>
> | 项 | 内容 |
> |---|---|
> | 原始开源项目 | https://github.com/ahmershahdev/course-enrollment-system （MIT License） |
> | 本仓库用途 | 在线选课系统课堂研讨与组合测试，保留原始业务逻辑 |
> | 环境 | 推荐 JDK 17 或 21、Maven 3.8+。生成双报告另装 Ant 1.10 并加入 PATH |
> | 测试范围 | 使用 com.courseenrollment 包，避免引用旧版 src/main/java/model |
>
> [小组分支和提交流程](CONTRIBUTING.md) · [组合测试材料](combinatorial-testing/)

## 课程筛选主案例（隋咏轩、周涛）

完整研讨设计、组合用例、执行结果、扩展分析和复现方法见[课程筛选组合测试 README](combinatorial-testing/results/README.md)。

## 小组快速开始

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
