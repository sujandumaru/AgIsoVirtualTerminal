set(CAN_STACK_GIT_TAG c1161dc026ee746bd89ac2c0de9fd292b66a44dd)
if(NOT TARGET isobus::Isobus)
  include(FetchContent)
  FetchContent_Declare(
    CAN_Stack
    GIT_REPOSITORY https://github.com/sujandumaru/AgIsoStack-plus-plus.git
    GIT_TAG ${CAN_STACK_GIT_TAG})
  FetchContent_MakeAvailable(CAN_Stack)
endif()
