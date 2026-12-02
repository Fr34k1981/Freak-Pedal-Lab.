cmake_minimum_required(VERSION 3.22.1)
project(freak_audio LANGUAGES CXX)

add_library(freak_audio SHARED freak_audio.cpp)
find_package(oboe REQUIRED CONFIG)
target_compile_features(freak_audio PRIVATE cxx_std_17)
target_link_libraries(freak_audio PRIVATE oboe::oboe log)
