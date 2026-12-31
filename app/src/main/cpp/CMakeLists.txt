cmake_minimum_required(VERSION 3.22.1)
project("kizzubrowser")

add_library(native-bridge SHARED native-bridge.cpp)

add_library(rust_adblock SHARED IMPORTED)
set_target_properties(rust_adblock PROPERTIES IMPORTED_LOCATION
    ${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/librust_adblock.so)

target_link_libraries(native-bridge rust_adblock log)
