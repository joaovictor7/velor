// swift-tools-version: 5.9
import PackageDescription
let package = Package(
  name: "_core_security",
  platforms: [
    .iOS("15.0")
  ],
  products: [
    .library(
      name: "_core_security",
      type: .none,
      targets: ["_core_security"]
    )
  ],
  dependencies: [
    .package(
      url: "https://github.com/google/GoogleSignIn-iOS.git",
      from: "10.1.0"
    )
  ],
  targets: [
    .target(
      name: "_core_security",
      dependencies: [
        .product(
          name: "GoogleSignIn",
          package: "GoogleSignIn-iOS"
        )
      ]
    )
  ]
)
