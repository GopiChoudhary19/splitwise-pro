import { useMutation, useQueryClient } from "@tanstack/react-query";

/**
 * A mutation that refreshes everything on screen once it succeeds. One expense touches balances, history, analytics
 * and notifications, so nothing is left to be refreshed by hand.
 */
export function useChange<Input = void, Output = unknown>(
  mutationFn: (input: Input) => Promise<Output>,
  onSuccess?: (output: Output) => void,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: (output) => {
      void queryClient.invalidateQueries();
      onSuccess?.(output);
    },
  });
}
