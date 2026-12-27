# 课堂研讨协作指南

组长付嘉一负责主讲及合并，邬昊文负责 PPT。请用模块名作为分支名，首次开发时从最新 main 创建。以下以选课模块为例。

```sh
git switch main
git pull --ff-only origin main
git switch -c test/enrollment
```

| 模块 | 分支 |
| --- | --- |
| Main | `test/main` |
| AuthenticationService | `test/authentication` |
| CourseManagementService | `test/course-management` |
| EnrollmentService | `test/enrollment` |
| StudentPortalService | `test/student-portal` |
| Student | `test/student` |
| ReportService | `test/report` |
| DataPersistenceService | `test/data-persistence` |
| Course | `test/course` |
| StudySchedule | `test/study-schedule` |

在 `src/test/java/com/courseenrollment/` 下按模块新增测试。组合测试材料放在 `combinatorial-testing/`，公共文档放在 `docs/`。构建配置由工具链负责人统一维护。保留业务基线，修复另开分支。

```sh
mvn clean test
git status --short
git add src/test/java/com/courseenrollment/EnrollmentServiceTest.java
git diff --cached
git commit -m "test: cover enrollment rules"
git push -u origin HEAD
```

请把示例路径换成自己的文件。提交前检查差异，排除运行数据、账号信息和本地报告。在 GitHub 发起合并到 main 的 Pull Request，写清测试场景、运行结果和已知缺陷。已有分支可直接切换，无需重复创建。

## 以下为原项目贡献说明

# Contributing to Online Course Enrollment System

First off, thank you for considering contributing to the Online Course Enrollment System! It's people like you that make this system such a great tool.

## Code of Conduct

This project and everyone participating in it is governed by our Code of Conduct. By participating, you are expected to uphold this code.

## How Can I Contribute?

### Reporting Bugs

Before creating bug reports, please check the issue list as you might find out that you don't need to create one. When you are creating a bug report, please include as many details as possible:

* Use a clear and descriptive title
* Describe the exact steps which reproduce the problem
* Provide specific examples to demonstrate the steps
* Describe the behavior you observed after following the steps
* Explain which behavior you expected to see instead and why
* Include screenshots if possible

### Suggesting Enhancements

Enhancement suggestions are tracked as GitHub issues. When creating an enhancement suggestion, please include:

* Use a clear and descriptive title
* Provide a step-by-step description of the suggested enhancement
* Provide specific examples to demonstrate the steps
* Describe the current behavior and explain which behavior you expected to see instead
* Explain why this enhancement would be useful

### Pull Requests

* Fill in the required template
* Do not include issue numbers in the PR title
* Include screenshots and animated GIFs in your pull request whenever possible
* Follow the Java coding style
* Include unit tests when adding new features
* Update documentation when changing core functionality

## Style Guides

### Git Commit Messages

* Use the present tense ("Add feature" not "Added feature")
* Use the imperative mood ("Move cursor to..." not "Moves cursor to...")
* Limit the first line to 72 characters or less
* Reference issues and pull requests liberally after the first line

### Java Style Guide

* Use 4 spaces for indentation
* Class names should be in PascalCase
* Method names should be in camelCase
* Constants should be in UPPER_SNAKE_CASE
* Follow the standard Java naming conventions
* Add comments for complex logic
* Keep methods focused and concise

### Documentation Style Guide

* Use Markdown for documentation
* Reference methods and classes using backticks
* Include code examples when necessary
* Keep explanations clear and concise

## Project Structure

When contributing, please maintain the existing project structure:

```
src/
├── main/
│   └── java/
│       └── com/
│           └── courseenrollment/
│               ├── model/
│               ├── service/
│               └── Main.java
└── test/
    └── java/
        └── com/
            └── courseenrollment/
                └── service/
```

## Getting Started

1. Fork the repository
2. Clone your fork
3. Create a new branch
4. Make your changes
5. Run the tests
6. Push to your fork
7. Create a Pull Request

## Development Process

1. Pick an issue to work on
2. Create a branch with a descriptive name
3. Write your code
4. Add tests
5. Update documentation
6. Submit a pull request

## Testing

* Write unit tests for new features
* Ensure all tests pass before submitting PR
* Follow existing test patterns
* Include both positive and negative test cases

## Questions?

Feel free to contact the project maintainers if you have any questions or need clarification.

Thank you for contributing! 🎉 