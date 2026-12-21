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
    ),
    .package(
      url: "https://github.com/firebase/firebase-ios-sdk.git",
      from: "13.1.1"
    )
  ],
  targets: [
    .target(
      name: "_core_security",
      dependencies: [
        .product(
          name: "GoogleSignIn",
          package: "GoogleSignIn-iOS"
        ),
        .product(
          name: "FirebaseAppCheck",
          package: "firebase-ios-sdk"
        )
      ]
    )
  ]
)
